/*
 * Copyright (C) Ludovico de Nittis
 * Modified by hidefbi, 2026. The changes are listed in NOTICE.md.
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

public class VaultException extends Exception {

    private static final long serialVersionUID = 1L;

    public enum Reason {
        BAD_PASSWORD_OR_DAMAGED,
        NOT_A_VAULT,
        TOO_LARGE,
        IO,
        INTERNAL,
        LIMIT_REACHED,
        REJECTED,
        ROLLED_BACK
    }

    private final Reason reason;

    public VaultException(final Reason reason, final Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
