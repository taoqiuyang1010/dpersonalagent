package com.deepersonal.deepersonal.server.identity.infrastructure;

import com.deepersonal.deepersonal.server.identity.domain.UserAccount;
import com.deepersonal.deepersonal.server.identity.domain.UserAccountRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** MyBatis-backed user lookup. */
@Repository
public class MyBatisUserAccountRepository implements UserAccountRepository {

  private final UserAccountMapper mapper;
  private final UserRoleMapper roleMapper;

  /**
   * Creates the repository.
   *
   * @param mapper user mapper
   * @param roleMapper role-code mapper
   */
  public MyBatisUserAccountRepository(UserAccountMapper mapper, UserRoleMapper roleMapper) {
    this.mapper = mapper;
    this.roleMapper = roleMapper;
  }

  @Override
  public Optional<UserAccount> findByLogin(String login) {
    return Optional.ofNullable(mapper.findByLogin(login)).map(MyBatisUserAccountRepository::toDomain);
  }

  @Override
  public Optional<UserAccount> findById(String id) {
    return Optional.ofNullable(mapper.findById(id)).map(MyBatisUserAccountRepository::toDomain);
  }

  @Override
  public List<String> findRoleCodes(String userId) {
    return roleMapper.findRoleCodes(userId);
  }

  private static UserAccount toDomain(UserAccountRow row) {
    return new UserAccount(
        row.getId(),
        row.getOrgId(),
        row.getLogin(),
        row.getDisplayName(),
        row.getStatus(),
        row.getPasswordHash());
  }
}
