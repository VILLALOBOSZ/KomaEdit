package com.komainu.moxia.edit;

/**
 * Cómo acaba una edición por ventanas. Se decide una vez, al parar de escribir; lo ya puesto se remata después
 * ({@link LateEffects}) y entonces se cuenta.
 */
final class BatchEnding {
    enum Outcome {
        /** También mientras nada la pare. */
        DONE,
        CANCELLED,
        /** Se paró en el límite de bloques de WorldEdit ({@code //limit}). */
        LIMIT,
        FAILED
    }

    private Outcome outcome = Outcome.DONE;
    private String reason;

    Outcome outcome() {
        return outcome;
    }

    /** Qué falló, o {@code null}. */
    String reason() {
        return reason;
    }

    boolean stopped() {
        return outcome != Outcome.DONE;
    }

    /** @param written si ya estaba escrita entera: entonces acaba como iba */
    boolean cancel(boolean written) {
        return !written && stop(Outcome.CANCELLED, null);
    }

    /**
     * Aunque fallara el último bloque: no quedaba nada por escribir, pero acabada no está.
     *
     * @return {@code false} si ya estaba parada: falló al rematar lo puesto y no se insiste
     */
    boolean fail(Outcome how, String why) {
        return stop(how, why);
    }

    private boolean stop(Outcome how, String why) {
        if (stopped()) {
            return false;
        }
        outcome = how;
        reason = why;
        return true;
    }
}
