package com.example.taskmanager.dto;

import java.time.LocalDateTime;

public record LabelResponse(Long id, String name, String color, LocalDateTime createdAt) {}
