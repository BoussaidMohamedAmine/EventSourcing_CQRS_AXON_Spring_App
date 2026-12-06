package ma.sdia.accounts.query.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import ma.sdia.accounts.query.entities.Account;
import ma.sdia.accounts.query.entities.AccountOperation;

import java.util.List;

/** Relevé de compte : le compte + l'historique de ses opérations. */
@Getter @AllArgsConstructor
public class AccountStatementDTO {
    private final Account account;
    private final List<AccountOperation> operations;
}
