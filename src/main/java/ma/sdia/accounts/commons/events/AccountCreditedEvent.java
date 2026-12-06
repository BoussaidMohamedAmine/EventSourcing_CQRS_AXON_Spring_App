package ma.sdia.accounts.commons.events;


public record AccountCreditedEvent(String accountId, double amount) {
}
