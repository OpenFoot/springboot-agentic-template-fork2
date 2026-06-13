package com.example.taskmanager.controller;

import com.example.taskmanager.dto.CreateLabelRequest;
import com.example.taskmanager.dto.LabelResponse;
import com.example.taskmanager.service.LabelService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @PostMapping("/labels")
    public ResponseEntity<LabelResponse> createLabel(@Valid @RequestBody CreateLabelRequest request) {
        LabelResponse response = labelService.createLabel(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/labels")
    public ResponseEntity<List<LabelResponse>> getAllLabels() {
        return ResponseEntity.ok(labelService.getAllLabels());
    }

    @PostMapping("/tasks/{id}/labels/{labelId}")
    public ResponseEntity<Void> attachLabelToTask(@PathVariable Long id, @PathVariable Long labelId) {
        labelService.attachLabelToTask(id, labelId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/tasks/{id}/labels/{labelId}")
    public ResponseEntity<Void> detachLabelFromTask(@PathVariable Long id, @PathVariable Long labelId) {
        labelService.detachLabelFromTask(id, labelId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tasks/{id}/labels")
    public ResponseEntity<List<LabelResponse>> getLabelsForTask(@PathVariable Long id) {
        return ResponseEntity.ok(labelService.getLabelsForTask(id));
    }
}
