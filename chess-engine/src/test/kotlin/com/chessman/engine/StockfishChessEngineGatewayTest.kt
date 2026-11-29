package com.chessman.engine

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPosition
import com.chessman.engine.jni.UciEngineTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class StockfishChessEngineGatewayTest {

    @Test
    fun `initializes engine, configures NNUE EvalFile, and finds best move`() = runBlocking {
        val transport = FakeUciEngineTransport(nnuePath = "/data/local/files/nnue/nn-1a298aa575a0.nnue")
        val gateway = StockfishChessEngineGateway(
            transport = transport,
            ioDispatcher = Dispatchers.IO,
            initTimeoutMillis = 3_000L,
            searchTimeoutBufferMillis = 3_000L,
        )

        val initResult = gateway.initialize()
        assertTrue(initResult is DomainResult.Success)
        assertTrue(transport.sentCommands.contains("setoption name EvalFile value /data/local/files/nnue/nn-1a298aa575a0.nnue"))
        assertTrue(transport.sentCommands.contains("ucinewgame"))

        val searchResult = gateway.findBestMove(ChessPosition.initial(), ChessDifficulty.MEDIUM)
        assertTrue(searchResult is DomainResult.Success)
        val success = (searchResult as DomainResult.Success).value
        assertEquals("e2e4", success.bestMoveUci)
        assertEquals("e7e5", success.ponderMoveUci)
        assertEquals(35, success.evaluationCentipawns)
        assertEquals(9, success.depth)
        assertTrue(transport.sentCommands.contains("setoption name Skill Level value 10"))

        gateway.shutdown()
        assertTrue(transport.shutdownCalled)
    }

    @Test
    fun `stopSearch interrupts active search and cancelled search drains stale bestmove`() = runBlocking {
        val goStartedLatch = CountDownLatch(1)
        val transport = FakeUciEngineTransport(
            delayBestMoveUntilStop = true,
            onGoReceived = { goStartedLatch.countDown() },
        )
        val gateway = StockfishChessEngineGateway(
            transport = transport,
            ioDispatcher = Dispatchers.IO,
            initTimeoutMillis = 3_000L,
            searchTimeoutBufferMillis = 5_000L,
        )
        assertTrue(gateway.initialize() is DomainResult.Success)

        val searchJob = launch(Dispatchers.Default) {
            gateway.findBestMove(ChessPosition.initial(), ChessDifficulty.HARD)
        }
        assertTrue("Expected go command to be sent", goStartedLatch.await(3, TimeUnit.SECONDS))

        // Cancel coroutine: gateway should send stop and drain bestmove before releasing mutex.
        searchJob.cancelAndJoin()
        assertTrue(transport.sentCommands.contains("stop"))

        // Next search should receive its own move cleanly without picking up a stale response.
        transport.delayBestMoveUntilStop = false
        transport.nextBestMove = "d2d4"
        val next = async(Dispatchers.Default) {
            gateway.findBestMove(ChessPosition.initial(), ChessDifficulty.EASY)
        }.await()
        assertTrue(next is DomainResult.Success)
        assertEquals("d2d4", (next as DomainResult.Success).value.bestMoveUci)

        gateway.shutdown()
    }

    @Test
    fun `returns failure when engine fails to start`() = runBlocking {
        val transport = FakeUciEngineTransport(startResult = false)
        val gateway = StockfishChessEngineGateway(
            transport = transport,
            ioDispatcher = Dispatchers.IO,
            initTimeoutMillis = 1_000L,
        )

        val result = gateway.initialize()
        assertTrue(result is DomainResult.Failure)
    }

    private class FakeUciEngineTransport(
        private val startResult: Boolean = true,
        private val nnuePath: String = "/tmp/nn-1a298aa575a0.nnue",
        @Volatile var delayBestMoveUntilStop: Boolean = false,
        @Volatile var nextBestMove: String = "e2e4",
        private val onGoReceived: (() -> Unit)? = null,
    ) : UciEngineTransport {

        val sentCommands: MutableList<String> = Collections.synchronizedList(mutableListOf())
        @Volatile
        var shutdownCalled = false

        private val outputs = LinkedBlockingQueue<String>()
        @Volatile
        private var closed = false
        @Volatile
        private var pendingGo = false

        override fun prepareNetworkFile(): String = nnuePath

        override fun start(): Boolean {
            closed = false
            return startResult
        }

        override fun sendCommand(command: String): Boolean {
            if (closed) return false
            sentCommands.add(command)
            when {
                command == "uci" -> {
                    outputs.offer("id name Stockfish 19")
                    outputs.offer("uciok")
                }
                command == "isready" -> {
                    outputs.offer("readyok")
                }
                command.startsWith("go ") -> {
                    if (delayBestMoveUntilStop) {
                        pendingGo = true
                        outputs.offer("info depth 4 score cp 12 pv e2e4")
                        onGoReceived?.invoke()
                    } else {
                        outputs.offer("info depth 9 score cp 35 pv $nextBestMove e7e5")
                        outputs.offer("bestmove $nextBestMove ponder e7e5")
                    }
                }
                command == "stop" -> {
                    if (pendingGo) {
                        pendingGo = false
                        outputs.offer("bestmove e2e4")
                    }
                }
                command == "quit" -> {
                    closed = true
                    outputs.offer(EOF_SENTINEL)
                }
            }
            return true
        }

        override fun readLine(): String? {
            if (closed) return null
            val line = outputs.take()
            return if (line == EOF_SENTINEL) null else line
        }

        override fun shutdown() {
            shutdownCalled = true
            closed = true
            outputs.offer(EOF_SENTINEL)
        }

        private companion object {
            const val EOF_SENTINEL = "__EOF__"
        }
    }
}
