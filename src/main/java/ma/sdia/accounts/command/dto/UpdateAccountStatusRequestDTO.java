package ma.sdia.accounts.command.dto;

import ma.sdia.accounts.commons.enums.AccountStatus;

public record UpdateAccountStatusRequestDTO(String accountId, AccountStatus status) {
}
