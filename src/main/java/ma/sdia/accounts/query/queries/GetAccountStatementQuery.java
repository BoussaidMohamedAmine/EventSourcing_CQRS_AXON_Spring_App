package ma.sdia.accounts.query.queries;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter @AllArgsConstructor
public class GetAccountStatementQuery {
    private final String accountId;
}
