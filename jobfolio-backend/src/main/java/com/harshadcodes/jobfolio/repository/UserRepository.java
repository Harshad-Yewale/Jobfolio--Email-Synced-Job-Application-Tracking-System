package com.harshadcodes.jobfolio.repository;

import com.harshadcodes.jobfolio.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    // Takes one attempt, but only while the user still has attempts left and isn't locked.
// Returns 0 when there is no attempt to take.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update User u set u.jobSearchFailedAttempts = u.jobSearchFailedAttempts + 1 " +
            "where u.id = :id and u.jobSearchFailedAttempts < :max and u.jobSearchLockedUntil is null")
    int reserveUnlockAttempt(@Param("id") Long id, @Param("max") int max);

    // Starts the lockout once all attempts are used
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update User u set u.jobSearchLockedUntil = :until " +
            "where u.id = :id and u.jobSearchFailedAttempts >= :max and u.jobSearchLockedUntil is null")
    int lockUnlockAttempts(@Param("id") Long id, @Param("max") int max, @Param("until") LocalDateTime until);

    // A lock that has run out gives the user a fresh set of attempts
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update User u set u.jobSearchFailedAttempts = 0, u.jobSearchLockedUntil = null " +
            "where u.id = :id and u.jobSearchLockedUntil is not null and u.jobSearchLockedUntil <= :now")
    int clearExpiredLock(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update User u set u.jobSearchUnlocked = true, u.jobSearchFailedAttempts = 0, " +
            "u.jobSearchLockedUntil = null where u.id = :id")
    int markJobSearchUnlocked(@Param("id") Long id);
}