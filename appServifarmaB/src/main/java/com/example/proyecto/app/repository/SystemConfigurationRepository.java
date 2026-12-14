package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.SystemConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SystemConfigurationRepository extends JpaRepository<SystemConfiguration, String> {

    Optional<SystemConfiguration> findByKey(String key);
}
