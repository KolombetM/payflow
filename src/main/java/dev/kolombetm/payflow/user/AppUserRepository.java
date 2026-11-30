package dev.kolombetm.payflow.user;

import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends Repository<AppUser, UUID> {
    Optional<AppUser> findByUserName(String userName);
    Optional<AppUser> findById(UUID userId);
}
