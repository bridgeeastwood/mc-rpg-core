package com.mcrpg.core.combat;

/** Numeric validation only. A well-formed client value is NOT server authorization. */
public final class StaminaPayloadValidation {
    private StaminaPayloadValidation() {}

    public static boolean isWellFormed(float value) {
        return Float.isFinite(value) && value >= 0.0F;
    }
}
