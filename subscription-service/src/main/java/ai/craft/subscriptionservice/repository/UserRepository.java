package ai.craft.subscriptionservice.repository;

import ai.craft.subscriptionservice.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
}
