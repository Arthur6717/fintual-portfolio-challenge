package com.challenge.fintual.accounts.application.ports.in;

import java.util.UUID;

/** @param accountId the id of the account just opened */
public record OpenedAccount(UUID accountId) {
}
