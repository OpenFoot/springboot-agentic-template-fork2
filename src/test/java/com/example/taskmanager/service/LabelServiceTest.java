package com.example.taskmanager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.taskmanager.domain.Label;
import com.example.taskmanager.domain.Task;
import com.example.taskmanager.domain.TaskPriority;
import com.example.taskmanager.domain.TaskStatus;
import com.example.taskmanager.dto.CreateLabelRequest;
import com.example.taskmanager.dto.LabelResponse;
import com.example.taskmanager.exception.DuplicateLabelNameException;
import com.example.taskmanager.exception.LabelAlreadyAttachedException;
import com.example.taskmanager.exception.LabelNotFoundException;
import com.example.taskmanager.exception.TaskNotFoundException;
import com.example.taskmanager.repository.LabelRepository;
import com.example.taskmanager.repository.TaskRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.tracing.Tracer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LabelServiceTest {

    @Mock
    private LabelRepository labelRepository;

    @Mock
    private TaskRepository taskRepository;

    private MeterRegistry meterRegistry;
    private LabelService labelService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        labelService = new LabelService(labelRepository, taskRepository, meterRegistry, Tracer.NOOP);
    }

    // ---- helpers ----

    private Label buildLabel(Long id, String name, String color) {
        Label label = new Label();
        label.setId(id);
        label.setName(name);
        label.setColor(color);
        label.setCreatedAt(LocalDateTime.now());
        return label;
    }

    private Task buildTask(Long id) {
        Task task = new Task();
        task.setId(id);
        task.setTitle("Task " + id);
        task.setStatus(TaskStatus.TODO);
        task.setPriority(TaskPriority.MEDIUM);
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        // labels collection must be mutable
        return task;
    }

    // ---- createLabel ----

    @Test
    void createLabel_withValidNameAndColor_returnsLabelResponse() {
        CreateLabelRequest request = new CreateLabelRequest("Bug", "#FF0000");
        Label saved = buildLabel(1L, "Bug", "#FF0000");

        when(labelRepository.existsByName("Bug")).thenReturn(false);
        when(labelRepository.save(any(Label.class))).thenReturn(saved);

        LabelResponse response = labelService.createLabel(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Bug");
        assertThat(response.color()).isEqualTo("#FF0000");
        assertThat(response.createdAt()).isNotNull();
        verify(labelRepository).save(any(Label.class));
    }

    @Test
    void createLabel_withDuplicateName_throwsDuplicateLabelNameException() {
        CreateLabelRequest request = new CreateLabelRequest("Bug", null);

        when(labelRepository.existsByName("Bug")).thenReturn(true);

        assertThatThrownBy(() -> labelService.createLabel(request))
                .isInstanceOf(DuplicateLabelNameException.class)
                .hasMessageContaining("Bug");

        verify(labelRepository, never()).save(any());
    }

    @Test
    void createLabel_withNullColor_savesLabelWithNullColor() {
        CreateLabelRequest request = new CreateLabelRequest("Feature", null);
        Label saved = buildLabel(2L, "Feature", null);

        when(labelRepository.existsByName("Feature")).thenReturn(false);
        when(labelRepository.save(any(Label.class))).thenReturn(saved);

        LabelResponse response = labelService.createLabel(request);

        assertThat(response.color()).isNull();
    }

    @Test
    void createLabel_incrementsCounter() {
        CreateLabelRequest request = new CreateLabelRequest("Bug", "#FF0000");
        Label saved = buildLabel(1L, "Bug", "#FF0000");
        when(labelRepository.existsByName("Bug")).thenReturn(false);
        when(labelRepository.save(any(Label.class))).thenReturn(saved);

        labelService.createLabel(request);

        assertThat(meterRegistry.counter("labels.created").count()).isEqualTo(1.0);
    }

    @Test
    void createLabel_duplicateName_doesNotIncrementCounter() {
        when(labelRepository.existsByName("Bug")).thenReturn(true);

        assertThatThrownBy(() -> labelService.createLabel(new CreateLabelRequest("Bug", null)))
                .isInstanceOf(DuplicateLabelNameException.class);

        assertThat(meterRegistry.counter("labels.created").count()).isEqualTo(0.0);
    }

    // ---- getAllLabels ----

    @Test
    void getAllLabels_withExistingLabels_returnsAllMapped() {
        Label l1 = buildLabel(1L, "Bug", "#FF0000");
        Label l2 = buildLabel(2L, "Feature", "#00FF00");
        when(labelRepository.findAll()).thenReturn(List.of(l1, l2));

        List<LabelResponse> result = labelService.getAllLabels();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(LabelResponse::name).containsExactlyInAnyOrder("Bug", "Feature");
    }

    @Test
    void getAllLabels_withEmptyRepository_returnsEmptyList() {
        when(labelRepository.findAll()).thenReturn(List.of());

        List<LabelResponse> result = labelService.getAllLabels();

        assertThat(result).isEmpty();
    }

    @Test
    void getAllLabels_mapsColorFieldCorrectly() {
        Label l = buildLabel(3L, "Hotfix", "#AABBCC");
        when(labelRepository.findAll()).thenReturn(List.of(l));

        List<LabelResponse> result = labelService.getAllLabels();

        assertThat(result.get(0).color()).isEqualTo("#AABBCC");
    }

    @Test
    void getAllLabels_recordsDuration() {
        when(labelRepository.findAll()).thenReturn(List.of());

        labelService.getAllLabels();

        assertThat(meterRegistry.timer("labels.findAll.duration").count()).isEqualTo(1L);
    }

    // ---- attachLabel ----

    @Test
    void attachLabel_withValidTaskAndLabel_addsLabelToTask() {
        Task task = buildTask(1L);
        Label label = buildLabel(10L, "Bug", "#FF0000");

        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        labelService.attachLabelToTask(1L, 10L);

        assertThat(task.getLabels()).contains(label);
    }

    @Test
    void attachLabel_incrementsCounter() {
        Task task = buildTask(1L);
        Label label = buildLabel(10L, "Bug", "#FF0000");
        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        labelService.attachLabelToTask(1L, 10L);

        assertThat(meterRegistry.counter("labels.attached").count()).isEqualTo(1.0);
    }

    @Test
    void attachLabel_withNonExistentTask_throwsTaskNotFoundException() {
        when(taskRepository.findByIdWithLabels(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> labelService.attachLabelToTask(99L, 10L))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void attachLabel_withNonExistentLabel_throwsLabelNotFoundException() {
        Task task = buildTask(1L);
        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> labelService.attachLabelToTask(1L, 99L))
                .isInstanceOf(LabelNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void attachLabel_withAlreadyAttachedLabel_throwsLabelAlreadyAttachedException() {
        Task task = buildTask(1L);
        Label label = buildLabel(10L, "Bug", "#FF0000");
        task.getLabels().add(label);

        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        assertThatThrownBy(() -> labelService.attachLabelToTask(1L, 10L))
                .isInstanceOf(LabelAlreadyAttachedException.class)
                .hasMessageContaining("10")
                .hasMessageContaining("1");
    }

    // ---- detachLabel ----

    @Test
    void detachLabel_withAttachedLabel_removesLabelFromTask() {
        Task task = buildTask(1L);
        Label label = buildLabel(10L, "Bug", "#FF0000");
        task.getLabels().add(label);

        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        labelService.detachLabelFromTask(1L, 10L);

        assertThat(task.getLabels()).doesNotContain(label);
    }

    @Test
    void detachLabel_incrementsCounter() {
        Task task = buildTask(1L);
        Label label = buildLabel(10L, "Bug", "#FF0000");
        task.getLabels().add(label);
        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        labelService.detachLabelFromTask(1L, 10L);

        assertThat(meterRegistry.counter("labels.detached").count()).isEqualTo(1.0);
    }

    @Test
    void detachLabel_withNonExistentTask_throwsTaskNotFoundException() {
        when(taskRepository.findByIdWithLabels(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> labelService.detachLabelFromTask(99L, 10L))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void detachLabel_withLabelNotAttachedToTask_throwsLabelNotFoundException() {
        Task task = buildTask(1L);
        Label label = buildLabel(10L, "Bug", "#FF0000");
        // label NOT added to task

        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(10L)).thenReturn(Optional.of(label));

        assertThatThrownBy(() -> labelService.detachLabelFromTask(1L, 10L))
                .isInstanceOf(LabelNotFoundException.class)
                .hasMessageContaining("10");
    }

    @Test
    void detachLabel_withNonExistentLabel_throwsLabelNotFoundException() {
        Task task = buildTask(1L);
        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));
        when(labelRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> labelService.detachLabelFromTask(1L, 77L))
                .isInstanceOf(LabelNotFoundException.class)
                .hasMessageContaining("77");
    }

    // ---- getLabelsForTask ----

    @Test
    void getLabelsForTask_withExistingTask_returnsMappedLabels() {
        Task task = buildTask(1L);
        Label l1 = buildLabel(10L, "Bug", "#FF0000");
        Label l2 = buildLabel(11L, "Feature", null);
        task.getLabels().add(l1);
        task.getLabels().add(l2);

        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));

        List<LabelResponse> result = labelService.getLabelsForTask(1L);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(LabelResponse::name).containsExactlyInAnyOrder("Bug", "Feature");
    }

    @Test
    void getLabelsForTask_withNonExistentTask_throwsTaskNotFoundException() {
        when(taskRepository.findByIdWithLabels(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> labelService.getLabelsForTask(99L))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getLabelsForTask_withTaskHavingNoLabels_returnsEmptyList() {
        Task task = buildTask(1L);
        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));

        List<LabelResponse> result = labelService.getLabelsForTask(1L);

        assertThat(result).isEmpty();
    }

    @Test
    void getLabelsForTask_recordsDuration() {
        Task task = buildTask(1L);
        when(taskRepository.findByIdWithLabels(1L)).thenReturn(Optional.of(task));

        labelService.getLabelsForTask(1L);

        assertThat(meterRegistry.timer("labels.getForTask.duration").count()).isEqualTo(1L);
    }
}
