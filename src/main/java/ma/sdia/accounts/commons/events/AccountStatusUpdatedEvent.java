package ma.sdia.accounts.commons.events;

import ma.sdia.accounts.commons.enums.AccountStatus;

public record AccountStatusUpdatedEvent(String accountId, AccountStatus fromStatus, AccountStatus toStatus) {
}
