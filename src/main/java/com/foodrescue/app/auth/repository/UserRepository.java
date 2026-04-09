package com.foodrescue.app.auth.repository;

import com.foodrescue.app.auth.domain.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByPhoneE164(String phoneE164);
}
