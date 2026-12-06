package ma.sdia.accounts.commons.events;


public record AccountDebitedEvent(String accountId, double amount) {
}
