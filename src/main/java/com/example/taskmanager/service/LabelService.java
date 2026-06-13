package com.example.taskmanager.service;

import com.example.taskmanager.domain.Label;
import com.example.taskmanager.domain.Task;
import com.example.taskmanager.dto.CreateLabelRequest;
import com.example.taskmanager.dto.LabelResponse;
import com.example.taskmanager.exception.DuplicateLabelNameException;
import com.example.taskmanager.exception.LabelAlreadyAttachedException;
import com.example.taskmanager.exception.LabelNotFoundException;
import com.example.taskmanager.exception.TaskNotFoundException;
import com.example.taskmanager.repository.LabelRepository;
import com.example.taskmanager.repository.TaskRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LabelService {

    private final LabelRepository labelRepository;
    private final TaskRepository taskRepository;
    private final MeterRegistry meterRegistry;
    private final Tracer tracer;
    private final Counter labelCreatedCounter;
    private final Counter labelAttachedCounter;
    private final Counter labelDetachedCounter;
    private final Timer findAllTimer;
    private final Timer getForTaskTimer;

    public LabelService(
            LabelRepository labelRepository,
            TaskRepository taskRepository,
            MeterRegistry meterRegistry,
            Tracer tracer) {
        this.labelRepository = labelRepository;
        this.taskRepository = taskRepository;
        this.meterRegistry = meterRegistry;
        this.tracer = tracer;
        this.labelCreatedCounter = Counter.builder("labels.created")
                .description("Number of labels created")
                .register(meterRegistry);
        this.labelAttachedCounter = Counter.builder("labels.attached")
                .description("Number of labels attached to tasks")
                .register(meterRegistry);
        this.labelDetachedCounter = Counter.builder("labels.detached")
                .description("Number of labels detached from tasks")
                .register(meterRegistry);
        this.findAllTimer = Timer.builder("labels.findAll.duration")
                .description("Time to fetch all labels")
                .register(meterRegistry);
        this.getForTaskTimer = Timer.builder("labels.getForTask.duration")
                .description("Time to fetch labels for a specific task")
                .register(meterRegistry);
    }

    @Transactional
    public LabelResponse createLabel(CreateLabelRequest request) {
        Span span = tracer.nextSpan().name("label.create").start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            // Do NOT tag user-supplied free-text (label name) onto the span — it may contain PII
            // and can enable log injection into tracing backends (Zipkin, Jaeger, OTLP).

            if (labelRepository.existsByName(request.name())) {
                throw new DuplicateLabelNameException(request.name());
            }
            Label label = new Label();
            label.setName(request.name());
            label.setColor(request.color());
            Label saved = labelRepository.save(label);

            labelCreatedCounter.increment();
            return toResponse(saved);
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> getAllLabels() {
        return findAllTimer.record(
                () -> labelRepository.findAll().stream().map(this::toResponse).toList());
    }

    @Transactional
    public void attachLabelToTask(Long taskId, Long labelId) {
        Task task = taskRepository.findByIdWithLabels(taskId).orElseThrow(() -> new TaskNotFoundException(taskId));
        Label label = labelRepository.findById(labelId).orElseThrow(() -> new LabelNotFoundException(labelId));
        if (task.getLabels().contains(label)) {
            throw new LabelAlreadyAttachedException(taskId, labelId);
        }
        task.getLabels().add(label);
        labelAttachedCounter.increment();
    }

    @Transactional
    public void detachLabelFromTask(Long taskId, Long labelId) {
        Task task = taskRepository.findByIdWithLabels(taskId).orElseThrow(() -> new TaskNotFoundException(taskId));
        Label label = labelRepository.findById(labelId).orElseThrow(() -> new LabelNotFoundException(labelId));
        if (!task.getLabels().contains(label)) {
            throw new LabelNotFoundException(labelId);
        }
        task.getLabels().remove(label);
        labelDetachedCounter.increment();
    }

    @Transactional(readOnly = true)
    public List<LabelResponse> getLabelsForTask(Long taskId) {
        return getForTaskTimer.record(() -> {
            Task task = taskRepository.findByIdWithLabels(taskId).orElseThrow(() -> new TaskNotFoundException(taskId));
            return task.getLabels().stream().map(this::toResponse).toList();
        });
    }

    private LabelResponse toResponse(Label label) {
        return new LabelResponse(label.getId(), label.getName(), label.getColor(), label.getCreatedAt());
    }
}
