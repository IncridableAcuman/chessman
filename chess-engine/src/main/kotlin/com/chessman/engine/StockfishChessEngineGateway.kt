package com.chessman.engine

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.gateway.ChessEngineGateway
import com.chessman.domain.gateway.EngineSearchResult
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPosition
import com.chessman.engine.jni.UciEngineTransport
import com.chessman.engine.uci.UciProtocolCodec
import com.chessman.engine.uci.UciSearchInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Coroutine-safe [ChessEngineGateway] implementation driving Stockfish over in-process UCI.
 */
class StockfishChessEngineGateway(
    private val transport: UciEngineTransport,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val initTimeoutMillis: Long = DEFAULT_INIT_TIMEOUT_MS,
    private val searchTimeoutBufferMillis: Long = DEFAULT_SEARCH_TIMEOUT_BUFFER_MS,
) : ChessEngineGateway {

    private val operationMutex = Mutex()

    @Volatile
    private var isInitialized: Boolean = false

    @Volatile
    private var isSearching: Boolean = false

    private var lastAppliedDifficulty: ChessDifficulty? = null
    private var readerScope: CoroutineScope? = null
    private var readerJob: Job? = null
    private var lineChannel: Channel<String> = Channel(Channel.UNLIMITED)

    override suspend fun initialize(): DomainResult<Unit> =
        operationMutex.withLock {
            initializeLocked()
        }

    override suspend fun findBestMove(
        position: ChessPosition,
        difficulty: ChessDifficulty,
    ): DomainResult<EngineSearchResult> = operationMutex.withLock {
        if (!isInitialized) {
            when (val initResult = initializeLocked()) {
                is DomainResult.Failure -> return@withLock initResult
                is DomainResult.Success -> Unit
            }
        }

        drainPendingLines()

        if (lastAppliedDifficulty != difficulty) {
            for (optionCmd in UciProtocolCodec.difficultyOptionCommands(difficulty)) {
                if (!sendCommandIo(optionCmd)) {
                    shutdownLocked()
                    return@withLock DomainResult.Failure(
                        DomainError.EngineFailure("Failed to configure engine difficulty '$difficulty'"),
                    )
                }
            }
            if (!sendCommandIo(UciProtocolCodec.CMD_IS_READY) || !awaitToken(UciProtocolCodec.RESP_READY_OK, initTimeoutMillis)) {
                shutdownLocked()
                return@withLock DomainResult.Failure(
                    DomainError.EngineFailure("Engine did not acknowledge difficulty configuration"),
                )
            }
            lastAppliedDifficulty = difficulty
        }

        if (!sendCommandIo(UciProtocolCodec.positionFenCommand(position))) {
            shutdownLocked()
            return@withLock DomainResult.Failure(
                DomainError.EngineFailure("Failed to send position to engine"),
            )
        }

        isSearching = true
        try {
            if (!sendCommandIo(UciProtocolCodec.goCommand(difficulty))) {
                shutdownLocked()
                return@withLock DomainResult.Failure(
                    DomainError.EngineFailure("Failed to start engine search"),
                )
            }

            val deadlineMs = difficulty.moveTimeMillis + searchTimeoutBufferMillis
            val searchResult = awaitBestMove(deadlineMs)
            if (searchResult != null) {
                return@withLock searchResult
            }

            // Timeout recovery: ask engine to stop and drain any delayed bestmove.
            sendCommandIo(UciProtocolCodec.CMD_STOP)
            val lateResult = awaitBestMove(DRAIN_AFTER_STOP_TIMEOUT_MS)
            if (lateResult == null) {
                shutdownLocked()
            }
            return@withLock lateResult ?: DomainResult.Failure(
                DomainError.EngineFailure("Engine search timed out after ${deadlineMs}ms"),
            )
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                sendCommandIo(UciProtocolCodec.CMD_STOP)
                awaitBestMove(DRAIN_AFTER_STOP_TIMEOUT_MS)
            }
            throw cancelled
        } finally {
            isSearching = false
        }
    }

    override suspend fun stopSearch() {
        if (!isSearching && !isInitialized) return
        withContext(ioDispatcher) {
            transport.sendCommand(UciProtocolCodec.CMD_STOP)
        }
    }

    override suspend fun shutdown() {
        withContext(NonCancellable) {
            if (isSearching) {
                withContext(ioDispatcher) {
                    transport.sendCommand(UciProtocolCodec.CMD_STOP)
                }
            }
            operationMutex.withLock {
                shutdownLocked()
            }
        }
    }

    private suspend fun initializeLocked(): DomainResult<Unit> {
        if (isInitialized) return DomainResult.Success(Unit)

        return try {
            val nnuePath = withContext(ioDispatcher) {
                transport.prepareNetworkFile()
            }
            val started = withContext(ioDispatcher) {
                transport.start()
            }
            if (!started) {
                return DomainResult.Failure(
                    DomainError.EngineFailure("Failed to start native Stockfish engine"),
                )
            }

            startReaderLoop()

            if (!sendCommandIo(UciProtocolCodec.CMD_UCI) ||
                !awaitToken(UciProtocolCodec.RESP_UCI_OK, initTimeoutMillis)
            ) {
                shutdownLocked()
                return DomainResult.Failure(
                    DomainError.EngineFailure("Stockfish did not complete UCI handshake"),
                )
            }

            sendCommandIo(UciProtocolCodec.setOptionCommand("Threads", "1"))
            sendCommandIo(UciProtocolCodec.setOptionCommand("Hash", "16"))
            if (!nnuePath.isNullOrBlank()) {
                sendCommandIo(UciProtocolCodec.setOptionCommand("EvalFile", nnuePath))
            }

            if (!sendCommandIo(UciProtocolCodec.CMD_IS_READY) ||
                !awaitToken(UciProtocolCodec.RESP_READY_OK, initTimeoutMillis)
            ) {
                shutdownLocked()
                return DomainResult.Failure(
                    DomainError.EngineFailure("Stockfish did not become ready after configuration"),
                )
            }

            sendCommandIo(UciProtocolCodec.CMD_NEW_GAME)
            if (!sendCommandIo(UciProtocolCodec.CMD_IS_READY) ||
                !awaitToken(UciProtocolCodec.RESP_READY_OK, initTimeoutMillis)
            ) {
                shutdownLocked()
                return DomainResult.Failure(
                    DomainError.EngineFailure("Stockfish failed post-newgame readiness check"),
                )
            }

            lastAppliedDifficulty = null
            isInitialized = true
            DomainResult.Success(Unit)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                shutdownLocked()
            }
            throw cancelled
        } catch (t: Throwable) {
            shutdownLocked()
            DomainResult.Failure(
                DomainError.EngineFailure("Stockfish initialization failed: ${t.message ?: t::class.simpleName}"),
            )
        }
    }

    private suspend fun shutdownLocked() {
        isSearching = false
        isInitialized = false
        lastAppliedDifficulty = null
        withContext(ioDispatcher) {
            runCatching { transport.shutdown() }
        }
        readerJob?.cancel()
        readerJob = null
        readerScope?.cancel()
        readerScope = null
        lineChannel.close()
        lineChannel = Channel(Channel.UNLIMITED)
    }

    private fun startReaderLoop() {
        readerJob?.cancel()
        lineChannel.close()
        val channel = Channel<String>(Channel.UNLIMITED)
        lineChannel = channel
        val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
        readerScope = scope
        readerJob = scope.launch {
            try {
                while (true) {
                    val line = transport.readLine() ?: break
                    channel.trySend(line)
                }
            } finally {
                channel.close()
            }
        }
    }

    private suspend fun sendCommandIo(command: String): Boolean = withContext(ioDispatcher) {
        transport.sendCommand(command)
    }

    private fun drainPendingLines() {
        while (lineChannel.tryReceive().isSuccess) {
            // Discard stale informational lines left between commands.
        }
    }

    private suspend fun awaitToken(expectedToken: String, timeoutMillis: Long): Boolean {
        val matched = withTimeoutOrNull(timeoutMillis) {
            for (line in lineChannel) {
                if (line.trim() == expectedToken) {
                    return@withTimeoutOrNull true
                }
            }
            false
        }
        return matched == true
    }

    private suspend fun awaitBestMove(timeoutMillis: Long): DomainResult<EngineSearchResult>? {
        var latestInfo: UciSearchInfo? = null
        return withTimeoutOrNull(timeoutMillis) {
            for (line in lineChannel) {
                UciProtocolCodec.parseInfoLine(line)?.let { info ->
                    latestInfo = info
                }
                val bestMove = UciProtocolCodec.parseBestMoveLine(line)
                if (bestMove != null) {
                    val result = UciProtocolCodec.toSearchResult(bestMove, latestInfo)
                    return@withTimeoutOrNull if (result != null) {
                        DomainResult.Success(result)
                    } else {
                        DomainResult.Failure(
                            DomainError.EngineFailure("Engine returned no legal move for position"),
                        )
                    }
                }
            }
            DomainResult.Failure(DomainError.EngineFailure("Engine output stream closed unexpectedly"))
        }
    }

    companion object {
        const val DEFAULT_INIT_TIMEOUT_MS: Long = 10_000L
        const val DEFAULT_SEARCH_TIMEOUT_BUFFER_MS: Long = 5_000L
        private const val DRAIN_AFTER_STOP_TIMEOUT_MS: Long = 1_500L
    }
}
