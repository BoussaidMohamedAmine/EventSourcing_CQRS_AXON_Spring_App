package ma.sdia.accounts.commons.events;

import ma.sdia.accounts.commons.enums.AccountStatus;

public record AccountActivatedEvent(String accountId, AccountStatus status) {
}
