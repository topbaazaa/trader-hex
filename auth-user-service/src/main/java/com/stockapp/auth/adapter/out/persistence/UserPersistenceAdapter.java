package com.stockapp.auth.adapter.out.persistence;

import com.stockapp.auth.application.port.out.UserRepositoryPort;
import com.stockapp.auth.domain.model.Role;
import com.stockapp.auth.domain.model.User;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class UserPersistenceAdapter implements UserRepositoryPort {

    private final SpringDataUserRepository repository;

    public UserPersistenceAdapter(SpringDataUserRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<User> findById(UUID id) {
        return repository.findById(id.toString()).map(this::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email).map(this::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return repository.existsByEmail(email);
    }

    @Override
    public User save(User user) {
        UserJpaEntity entity = toEntity(user);
        return toDomain(repository.save(entity));
    }

    private User toDomain(UserJpaEntity e) {
        Set<Role> roles = e.getRoles().stream().map(Role::valueOf).collect(Collectors.toSet());
        return new User(UUID.fromString(e.getId()), e.getEmail(), e.getFullName(),
                e.getPasswordHash(), e.getTradingPinHash(), roles, e.getCreatedAt());
    }

    private UserJpaEntity toEntity(User u) {
        UserJpaEntity e = new UserJpaEntity();
        e.setId(u.getId().toString());
        e.setEmail(u.getEmail());
        e.setFullName(u.getFullName());
        e.setPasswordHash(u.getPasswordHash());
        e.setTradingPinHash(u.getTradingPinHash());
        e.setRoles(u.getRoles().stream().map(Enum::name).collect(Collectors.toSet()));
        e.setCreatedAt(u.getCreatedAt());
        return e;
    }
}
