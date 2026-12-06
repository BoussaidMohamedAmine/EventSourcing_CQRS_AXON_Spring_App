package ma.sdia.accounts.query.repositories;

import ma.sdia.accounts.query.entities.Account;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, String> {
}
