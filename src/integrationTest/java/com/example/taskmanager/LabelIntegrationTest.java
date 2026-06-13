package com.example.taskmanager;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.taskmanager.domain.TaskPriority;
import com.example.taskmanager.dto.CreateLabelRequest;
import com.example.taskmanager.dto.CreateTaskRequest;
import com.example.taskmanager.dto.LabelResponse;
import com.example.taskmanager.dto.TaskResponse;
import com.example.taskmanager.repository.LabelRepository;
import com.example.taskmanager.repository.TaskRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.security.user.name=testuser", "spring.security.user.password=testpass"})
@Testcontainers
class LabelIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    private TestRestTemplate authed;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        authed = restTemplate.withBasicAuth("testuser", "testpass");
        jdbcTemplate.execute("DELETE FROM task_labels");
        taskRepository.deleteAll();
        labelRepository.deleteAll();
    }

    // ---- helpers ----

    private LabelResponse createLabel(String name, String color) {
        CreateLabelRequest req = new CreateLabelRequest(name, color);
        ResponseEntity<LabelResponse> resp = authed.postForEntity("/labels", req, LabelResponse.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return resp.getBody();
    }

    private TaskResponse createTask(String title) {
        CreateTaskRequest req = new CreateTaskRequest(title, null, TaskPriority.MEDIUM, null);
        ResponseEntity<TaskResponse> resp = authed.postForEntity("/tasks", req, TaskResponse.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return resp.getBody();
    }

    // ---- POST /labels ----

    @Test
    void POST_labels_withValidPayload_returns201AndBody() {
        ResponseEntity<LabelResponse> response =
                authed.postForEntity("/labels", new CreateLabelRequest("Bug", "#FF0000"), LabelResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).isNotNull();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().name()).isEqualTo("Bug");
        assertThat(response.getBody().color()).isEqualTo("#FF0000");
        assertThat(response.getBody().id()).isNotNull();
        assertThat(response.getBody().createdAt()).isNotNull();
    }

    @Test
    void POST_labels_withDuplicateName_returns409() {
        createLabel("Duplicate", null);

        ResponseEntity<String> response =
                authed.postForEntity("/labels", new CreateLabelRequest("Duplicate", null), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // ---- GET /labels ----

    @Test
    void GET_labels_returnsAllPersistedLabels() {
        createLabel("Bug", "#FF0000");
        createLabel("Feature", "#00FF00");

        ResponseEntity<List<LabelResponse>> response = authed.exchange(
                "/labels", HttpMethod.GET, null, new ParameterizedTypeReference<List<LabelResponse>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(2);
        assertThat(response.getBody()).extracting(LabelResponse::name).containsExactlyInAnyOrder("Bug", "Feature");
    }

    @Test
    void GET_labels_emptyDatabase_returnsEmptyArray() {
        ResponseEntity<List<LabelResponse>> response = authed.exchange(
                "/labels", HttpMethod.GET, null, new ParameterizedTypeReference<List<LabelResponse>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEmpty();
    }

    // ---- POST /tasks/{id}/labels/{labelId} ----

    @Test
    void POST_tasks_id_labels_labelId_attachesLabel_returns204() {
        TaskResponse task = createTask("Task with label");
        LabelResponse label = createLabel("Bug", "#FF0000");

        ResponseEntity<Void> response =
                authed.postForEntity("/tasks/" + task.id() + "/labels/" + label.id(), null, Void.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<List<LabelResponse>> labelsResp = authed.exchange(
                "/tasks/" + task.id() + "/labels",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<LabelResponse>>() {});
        assertThat(labelsResp.getBody()).extracting(LabelResponse::name).contains("Bug");
    }

    @Test
    void POST_tasks_id_labels_labelId_nonExistentTask_returns404() {
        LabelResponse label = createLabel("Bug", "#FF0000");

        ResponseEntity<String> response = authed.postForEntity("/tasks/99999/labels/" + label.id(), null, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- DELETE /tasks/{id}/labels/{labelId} ----

    @Test
    void DELETE_tasks_id_labels_labelId_detachesLabel_returns204() {
        TaskResponse task = createTask("Task");
        LabelResponse label = createLabel("Bug", "#FF0000");

        authed.postForEntity("/tasks/" + task.id() + "/labels/" + label.id(), null, Void.class);

        authed.delete("/tasks/" + task.id() + "/labels/" + label.id());

        ResponseEntity<List<LabelResponse>> labelsResp = authed.exchange(
                "/tasks/" + task.id() + "/labels",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<LabelResponse>>() {});
        assertThat(labelsResp.getBody()).isEmpty();
    }

    @Test
    void DELETE_tasks_id_labels_labelId_notAttached_returns404() {
        TaskResponse task = createTask("Task");
        LabelResponse label = createLabel("Bug", null);

        ResponseEntity<String> response =
                authed.exchange("/tasks/" + task.id() + "/labels/" + label.id(), HttpMethod.DELETE, null, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- GET /tasks/{id}/labels ----

    @Test
    void GET_tasks_id_labels_returnsAttachedLabels() {
        TaskResponse task = createTask("Task");
        LabelResponse l1 = createLabel("Bug", "#FF0000");
        LabelResponse l2 = createLabel("Feature", "#00FF00");

        authed.postForEntity("/tasks/" + task.id() + "/labels/" + l1.id(), null, Void.class);
        authed.postForEntity("/tasks/" + task.id() + "/labels/" + l2.id(), null, Void.class);

        ResponseEntity<List<LabelResponse>> response = authed.exchange(
                "/tasks/" + task.id() + "/labels",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<LabelResponse>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(2);
        assertThat(response.getBody()).extracting(LabelResponse::name).containsExactlyInAnyOrder("Bug", "Feature");
    }

    @Test
    void GET_tasks_id_labels_nonExistentTask_returns404() {
        ResponseEntity<String> response = authed.exchange("/tasks/99999/labels", HttpMethod.GET, null, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
