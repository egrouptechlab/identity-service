package com.stride.identity.auth.service;

import org.springframework.data.jpa.repository.JpaRepository;

/** Reads customer profile records needed for central authentication. */
public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {}
