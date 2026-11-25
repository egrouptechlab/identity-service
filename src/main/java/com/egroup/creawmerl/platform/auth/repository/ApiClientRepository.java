package com.egroup.creawmerl.platform.auth.repository;

import com.egroup.creawmerl.platform.auth.model.ApiClient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Third-party API clients. */
public interface ApiClientRepository extends JpaRepository<ApiClient, Integer> {

    /** The client a sign-in names, whatever its status; the caller checks it may sign in. */
    Optional<ApiClient> findByClientKeyAndDeletedFalse(String clientKey);
}
