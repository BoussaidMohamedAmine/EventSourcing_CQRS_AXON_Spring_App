package ma.sdia.accounts;

import ma.sdia.accounts.command.aggregates.AccountAggregate;
import ma.sdia.accounts.command.commands.*;
import ma.sdia.accounts.commons.enums.AccountStatus;
import ma.sdia.accounts.commons.events.*;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.FixtureConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests des règles métier de l'agrégat : given(événements) / when(commande) / expect(événements | exception). */
class AccountAggregateTest {

    private static final String ID = "acc-1";
    private FixtureConfiguration<AccountAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(AccountAggregate.class);
    }

    private Object[] activeAccount(double balance) {
        return new Object[]{
                new AccountCreatedEvent(ID, balance, "MAD", AccountStatus.CREATED),
                new AccountActivatedEvent(ID, AccountStatus.ACTIVATED)};
    }

    @Test
    void addAccount_emitsCreatedThenActivated() {
        fixture.givenNoPriorActivity()
                .when(new AddAccountCommand(ID, 1000, "MAD"))
                .expectEvents(new AccountCreatedEvent(ID, 1000, "MAD", AccountStatus.CREATED),
                        new AccountActivatedEvent(ID, AccountStatus.ACTIVATED));
    }

    @Test
    void addAccount_negativeBalance_rejected() {
        fixture.givenNoPriorActivity()
                .when(new AddAccountCommand(ID, -1, "MAD"))
                .expectException(IllegalArgumentException.class);
    }

    @Test
    void credit_activeAccount() {
        fixture.given(activeAccount(100))
                .when(new CreditAccountCommand(ID, 50))
                .expectEvents(new AccountCreditedEvent(ID, 50))
                .expectState(a -> org.junit.jupiter.api.Assertions.assertEquals(150, a.getCurrentBalance()));
    }

    @Test
    void debit_insufficientBalance_rejected() {
        fixture.given(activeAccount(100))
                .when(new DebitAccountCommand(ID, 500))
                .expectException(IllegalStateException.class)
                .expectNoEvents();
    }

    @Test
    void debit_sufficientBalance() {
        fixture.given(activeAccount(100))
                .when(new DebitAccountCommand(ID, 40))
                .expectEvents(new AccountDebitedEvent(ID, 40));
    }

    @Test
    void operations_onSuspendedAccount_rejected() {
        fixture.given(activeAccount(100))
                .andGiven(new AccountStatusUpdatedEvent(ID, AccountStatus.ACTIVATED, AccountStatus.SUSPENDED))
                .when(new CreditAccountCommand(ID, 10))
                .expectException(IllegalStateException.class);
    }

    @Test
    void updateStatus() {
        fixture.given(activeAccount(100))
                .when(new UpdateAccountStatusCommand(ID, AccountStatus.BLOCKED))
                .expectEvents(new AccountStatusUpdatedEvent(ID, AccountStatus.ACTIVATED, AccountStatus.BLOCKED));
    }

    @Test
    void updateStatus_sameStatus_rejected() {
        fixture.given(activeAccount(100))
                .when(new UpdateAccountStatusCommand(ID, AccountStatus.ACTIVATED))
                .expectException(IllegalStateException.class);
    }
}
