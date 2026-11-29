package com.chessman.engine

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.rules.ChessRulesEngine
import com.chessman.domain.rules.FenCodec
import com.chessman.engine.jni.StockfishJniTransport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StockfishJniIntegrationTest {

    @Test
    fun stockfishInitializesWithNnueAndReturnsLegalMoves() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val gateway = StockfishChessEngineGateway(StockfishJniTransport(context))

        val initResult = gateway.initialize()
        assertTrue("Expected Stockfish initialization success, got $initResult", initResult is DomainResult.Success)

        val initial = ChessPosition.initial()
        val searchResult = gateway.findBestMove(initial, ChessDifficulty.BEGINNER)
        assertTrue("Expected best move result, got $searchResult", searchResult is DomainResult.Success)

        val uci = (searchResult as DomainResult.Success).value.bestMoveUci
        val legal = ChessRulesEngine.findLegalMoveByUci(initial, uci)
        assertNotNull("Engine move '$uci' must be legal", legal)

        // Verify mate-in-1 tactical position
        val mateInOne = (FenCodec.parse("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1") as DomainResult.Success).value
        val mateResult = gateway.findBestMove(mateInOne, ChessDifficulty.MEDIUM)
        assertTrue(mateResult is DomainResult.Success)
        val mateUci = (mateResult as DomainResult.Success).value.bestMoveUci
        assertTrue("Expected legal move in mate-in-1 position, got $mateUci", ChessRulesEngine.findLegalMoveByUci(mateInOne, mateUci) != null)

        gateway.shutdown()
    }
}
