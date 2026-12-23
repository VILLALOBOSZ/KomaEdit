package com.komainu.moxia.edit;

import com.komainu.moxia.edit.BatchEnding.Outcome;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BatchEndingTest {
    private final BatchEnding ending = new BatchEnding();

    @Test
    void failingOnTheVeryLastBlockIsNotDone() {
        assertTrue(ending.fail(Outcome.FAILED, "motivo"), "queda rematar lo ya puesto");

        assertEquals(Outcome.FAILED, ending.outcome());
        assertEquals("motivo", ending.reason());
    }

    @Test
    void theLimitOnTheVeryLastBlockIsNotDone() {
        assertTrue(ending.fail(Outcome.LIMIT, null));

        assertEquals(Outcome.LIMIT, ending.outcome());
    }

    @Test
    void cancellingWhatIsAlreadyWrittenLeavesItDone() {
        assertFalse(ending.cancel(true));

        assertEquals(Outcome.DONE, ending.outcome());
    }

    @Test
    void aSecondFailureGivesUpAndKeepsTheFirstReason() {
        ending.fail(Outcome.FAILED, "primero");

        assertFalse(ending.fail(Outcome.FAILED, "segundo"));
        assertEquals("primero", ending.reason());
    }

    @Test
    void failingWhileSettlingACancelledEditGivesUp() {
        ending.cancel(false);

        assertFalse(ending.fail(Outcome.FAILED, "motivo"));
        assertEquals(Outcome.CANCELLED, ending.outcome());
    }
}
