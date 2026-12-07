/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

public final class PinEnvelope {

    private static final byte[] VERIFIER_PLAIN = "cryptcage-pin-ok".getBytes(StandardCharsets.UTF_8);
    private static final byte[] VERIFIER_AAD = "cryptcage-pin-verifier".getBytes(StandardCharsets.UTF_8);

    private PinEnvelope() {
    }

    public static byte[] deriveKey(final char[] pin, final byte[] salt, final int iterations)
            throws GeneralSecurityException {
        return PinRules.hash(pin, salt, iterations);
    }

    public static byte[] verifier(final byte[] key) throws GeneralSecurityException {
        return Cryptox.seal(key, VERIFIER_AAD, VERIFIER_PLAIN);
    }

    public static boolean verifies(final byte[] key, final byte[] verifier) {
        try {
            return Arrays.equals(Cryptox.open(key, VERIFIER_AAD, verifier), VERIFIER_PLAIN);
        } catch (GeneralSecurityException | RuntimeException e) {
            return false;
        }
    }

    public static byte[] wrapForVault(final byte[] key, final String vault, final byte[] inner)
            throws GeneralSecurityException {
        return Cryptox.seal(key, aad(vault), inner);
    }

    public static byte[] unwrapForVault(final byte[] key, final String vault, final byte[] outer)
            throws GeneralSecurityException {
        return Cryptox.open(key, aad(vault), outer);
    }

    private static byte[] aad(final String vault) {
        return ("cryptcage-vault:" + vault).getBytes(StandardCharsets.UTF_8);
    }
}
