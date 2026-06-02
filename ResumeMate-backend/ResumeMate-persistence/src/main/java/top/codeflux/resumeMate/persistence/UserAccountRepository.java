package top.codeflux.resumeMate.persistence;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import top.codeflux.resumeMate.domain.AuthModels.UserAccount;

import java.util.Optional;

@Repository
public class UserAccountRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<UserAccount> rowMapper = (rs, rowNum) -> new UserAccount(
            rs.getString("id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getString("created_at"),
            rs.getString("updated_at")
    );

    public UserAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<UserAccount> findByUsername(String username) {
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    """
                            SELECT id, username, password_hash, created_at, updated_at
                            FROM app_user
                            WHERE username = ?
                            """,
                    rowMapper,
                    username
            ));
        } catch (EmptyResultDataAccessException error) {
            return Optional.empty();
        }
    }

    public boolean existsByUsername(String username) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_user WHERE username = ?",
                Integer.class,
                username
        );
        return count != null && count > 0;
    }

    public UserAccount save(UserAccount user) {
        jdbcTemplate.update(
                """
                        INSERT INTO app_user (id, username, password_hash)
                        VALUES (?, ?, ?)
                        """,
                user.id(),
                user.username(),
                user.passwordHash()
        );
        return findByUsername(user.username()).orElse(user);
    }
}
