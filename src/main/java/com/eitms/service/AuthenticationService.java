package com.eitms.service;

import com.eitms.dao.AccountDao;
import com.eitms.security.SessionUser;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Logger;

public final class AuthenticationService {
    private static final Logger LOGGER = Logger.getLogger(AuthenticationService.class.getName());
    private final AccountDao accounts;

    public AuthenticationService(AccountDao accounts) {
        this.accounts = accounts;
    }

    public Optional<SessionUser> authenticate(String email, String password) throws SQLException {
        if (email == null || password == null || email.isBlank() || password.isEmpty()) {
            return Optional.empty();
        }

        Optional<AccountDao.LoginAccount> match =
                accounts.findForLogin(email.trim().toLowerCase(Locale.ROOT));
        if (match.isEmpty()) {
            return Optional.empty();
        }

        AccountDao.LoginAccount account = match.get();
        if (!"ACTIVE".equals(account.accountStatus())
                || account.passwordHash() == null
                || account.passwordHash().isBlank()) {
            return Optional.empty();
        }

        try {
            return BCrypt.checkpw(password, account.passwordHash())
                    ? Optional.of(account.user())
                    : Optional.empty();
        } catch (IllegalArgumentException exception) {
            LOGGER.warning("An active account has an invalid stored BCrypt hash.");
            return Optional.empty();
        }
    }
}
