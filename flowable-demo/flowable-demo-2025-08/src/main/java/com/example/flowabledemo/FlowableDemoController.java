package com.example.flowabledemo;

import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class FlowableDemoController {
    private final RepositoryService repositoryService;
    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final HistoryService historyService;

    public FlowableDemoController(
            RepositoryService repositoryService,
            RuntimeService runtimeService,
            TaskService taskService,
            HistoryService historyService) {

        this.repositoryService = repositoryService;
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.historyService = historyService;
    }

    @GetMapping("/definitions")
    public List<Map<String, Object>> definitions() {

        return repositoryService
                .createProcessDefinitionQuery()
                .list()
                .stream()
                .map(definition -> {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("id", definition.getId());
                    result.put("key", definition.getKey());
                    result.put("name", definition.getName());
                    result.put("version", definition.getVersion());
                    return result;
                })
                .toList();
    }

    @PostMapping("/processes/start")
    public Map<String, Object> startProcess() {
        ProcessInstance instance = runtimeService.startProcessInstanceByKey("simpleApproval");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("processInstanceId", instance.getProcessInstanceId());
        result.put("processDefinitionId", instance.getProcessDefinitionId());
        result.put("processDefinitionKey", instance.getProcessDefinitionKey());
        return result;
    }

    @GetMapping("/tasks")
    public List<Map<String, Object>> tasks(@RequestParam(defaultValue = "manager") String assignee) {
        List<Task> tasks = taskService
                .createTaskQuery()
                .taskAssignee(assignee)
                .list();

        return tasks.stream()
                .map(task -> {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("id", task.getId());
                    result.put("name", task.getName());
                    result.put("assignee", task.getAssignee());
                    result.put("processInstanceId", task.getProcessInstanceId());
                    return result;
                })
                .toList();
    }

    @PostMapping("/tasks/{taskId}/complete")
    public Map<String, Object> completeTask(@PathVariable String taskId) {
        taskService.complete(taskId);
        return Map.of("message", "Task completed", "taskId", taskId);
    }

    @GetMapping("/processes/{processInstanceId}")
    public Map<String, Object> getProcess(@PathVariable String processInstanceId) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();

        return Map.of(
                "running",
                instance != null
        );
    }

    @GetMapping("/history/{processInstanceId}")
    public Map<String, Object> history(@PathVariable String processInstanceId) {
        HistoricProcessInstance instance = historyService
                .createHistoricProcessInstanceQuery()
                .processInstanceId(
                        processInstanceId
                )
                .singleResult();
        if (instance == null) {
            return Map.of(
                    "found",
                    false
            );
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("found", true);
        result.put("processInstanceId", instance.getId());
        result.put("processDefinitionId", instance.getProcessDefinitionId());
        result.put("startTime", instance.getStartTime());
        result.put("endTime", instance.getEndTime());

        return result;
    }
}
