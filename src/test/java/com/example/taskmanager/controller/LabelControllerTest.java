package com.example.taskmanager.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.taskmanager.dto.CreateLabelRequest;
import com.example.taskmanager.dto.LabelResponse;
import com.example.taskmanager.exception.DuplicateLabelNameException;
import com.example.taskmanager.exception.GlobalExceptionHandler;
import com.example.taskmanager.exception.LabelAlreadyAttachedException;
import com.example.taskmanager.exception.LabelNotFoundException;
import com.example.taskmanager.exception.TaskNotFoundException;
import com.example.taskmanager.service.LabelService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LabelController.class)
@Import(GlobalExceptionHandler.class)
class LabelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LabelService labelService;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    private LabelResponse sampleLabel() {
        return new LabelResponse(1L, "Bug", "#FF0000", LocalDateTime.now());
    }

    // ---- POST /labels ----

    @Test
    void POST_labels_withValidPayload_returns201AndBody() throws Exception {
        when(labelService.createLabel(any(CreateLabelRequest.class))).thenReturn(sampleLabel());

        mockMvc.perform(
                        post("/labels")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"name":"Bug","color":"#FF0000"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/labels/1")))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Bug"))
                .andExpect(jsonPath("$.color").value("#FF0000"));
    }

    @Test
    void POST_labels_withBlankName_returns400() throws Exception {
        mockMvc.perform(
                        post("/labels")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"name":"","color":"#FF0000"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void POST_labels_withMissingName_returns400() throws Exception {
        mockMvc.perform(
                        post("/labels")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"color":"#FF0000"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void POST_labels_withInvalidColor_returns400() throws Exception {
        mockMvc.perform(
                        post("/labels")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"name":"Bug","color":"red"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void POST_labels_withDuplicateName_returns409() throws Exception {
        when(labelService.createLabel(any(CreateLabelRequest.class))).thenThrow(new DuplicateLabelNameException("Bug"));

        mockMvc.perform(post("/labels")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {"name":"Bug"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Bug")));
    }

    @Test
    void POST_labels_withoutColor_returns201() throws Exception {
        LabelResponse noColor = new LabelResponse(2L, "Feature", null, LocalDateTime.now());
        when(labelService.createLabel(any(CreateLabelRequest.class))).thenReturn(noColor);

        mockMvc.perform(
                        post("/labels")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                {"name":"Feature"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Feature"));
    }

    // ---- GET /labels ----

    @Test
    void GET_labels_returnsAllPersistedLabels() throws Exception {
        LabelResponse l1 = new LabelResponse(1L, "Bug", "#FF0000", LocalDateTime.now());
        LabelResponse l2 = new LabelResponse(2L, "Feature", "#00FF00", LocalDateTime.now());
        when(labelService.getAllLabels()).thenReturn(List.of(l1, l2));

        mockMvc.perform(get("/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Bug"))
                .andExpect(jsonPath("$[1].name").value("Feature"));
    }

    @Test
    void GET_labels_emptyDatabase_returnsEmptyArray() throws Exception {
        when(labelService.getAllLabels()).thenReturn(List.of());

        mockMvc.perform(get("/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---- POST /tasks/{id}/labels/{labelId} ----

    @Test
    void POST_tasks_id_labels_labelId_attachesLabel_returns204() throws Exception {
        doNothing().when(labelService).attachLabelToTask(1L, 10L);

        mockMvc.perform(post("/tasks/1/labels/10")).andExpect(status().isNoContent());
    }

    @Test
    void POST_tasks_id_labels_labelId_nonExistentTask_returns404() throws Exception {
        doThrow(new TaskNotFoundException(99L)).when(labelService).attachLabelToTask(99L, 10L);

        mockMvc.perform(post("/tasks/99/labels/10"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void POST_tasks_id_labels_labelId_alreadyAttached_returns409() throws Exception {
        doThrow(new LabelAlreadyAttachedException(1L, 10L)).when(labelService).attachLabelToTask(1L, 10L);

        mockMvc.perform(post("/tasks/1/labels/10"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---- DELETE /tasks/{id}/labels/{labelId} ----

    @Test
    void DELETE_tasks_id_labels_labelId_detachesLabel_returns204() throws Exception {
        doNothing().when(labelService).detachLabelFromTask(1L, 10L);

        mockMvc.perform(delete("/tasks/1/labels/10")).andExpect(status().isNoContent());
    }

    @Test
    void DELETE_tasks_id_labels_labelId_notAttached_returns404() throws Exception {
        doThrow(new LabelNotFoundException(10L)).when(labelService).detachLabelFromTask(1L, 10L);

        mockMvc.perform(delete("/tasks/1/labels/10"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void DELETE_tasks_id_labels_labelId_nonExistentTask_returns404() throws Exception {
        doThrow(new TaskNotFoundException(99L)).when(labelService).detachLabelFromTask(99L, 10L);

        mockMvc.perform(delete("/tasks/99/labels/10"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---- GET /tasks/{id}/labels ----

    @Test
    void GET_tasks_id_labels_returnsAttachedLabels() throws Exception {
        LabelResponse l = new LabelResponse(10L, "Bug", "#FF0000", LocalDateTime.now());
        when(labelService.getLabelsForTask(1L)).thenReturn(List.of(l));

        mockMvc.perform(get("/tasks/1/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Bug"));
    }

    @Test
    void GET_tasks_id_labels_nonExistentTask_returns404() throws Exception {
        when(labelService.getLabelsForTask(99L)).thenThrow(new TaskNotFoundException(99L));

        mockMvc.perform(get("/tasks/99/labels"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("99")));
    }

    @Test
    void GET_tasks_id_labels_noLabels_returnsEmptyArray() throws Exception {
        when(labelService.getLabelsForTask(1L)).thenReturn(List.of());

        mockMvc.perform(get("/tasks/1/labels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
