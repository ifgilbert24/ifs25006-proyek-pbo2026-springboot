package org.delcom.ifs25006springbootpayroll.adapter.repository;

import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;

import java.util.Optional;

/**
 * Implementasi repositori pengguna dalam memori.
 */
public class InMemoryUserRepository extends InMemoryRepository<User> implements IUserRepository {

    @Override
    protected int getId(User entity) {
        return entity.getId();
    }

    @Override
    protected void setId(User entity, int id) {
        entity.setId(id);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        String normalized = username.trim().toLowerCase();
        return findBy(u -> u.getUsername().equals(normalized)).stream().findFirst();
    }

    @Override
    public long countActiveByRole(Role role) {
        return findBy(u -> u.isActive() && u.getRole() == role).size();
    }
}
