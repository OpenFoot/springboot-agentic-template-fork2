package com.example.taskmanager.repository;

import com.example.taskmanager.domain.Label;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LabelRepository extends JpaRepository<Label, Long> {

    boolean existsByName(String name);
}
