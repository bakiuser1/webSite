package com.website.ai.agentlab.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.website.ai.agentlab.dto.AgentLabExerciseRequest;
import com.website.ai.agentlab.entity.AgentLabEvent;
import com.website.ai.agentlab.entity.AgentLabLessonProgress;
import com.website.ai.agentlab.entity.AgentLabRun;
import com.website.ai.agentlab.model.RouteDecision;
import com.website.ai.agentlab.repository.AgentLabEventRepository;
import com.website.ai.agentlab.repository.AgentLabLessonProgressRepository;
import com.website.ai.agentlab.repository.AgentLabRunRepository;
import com.website.ai.service.ModelConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.task.TaskExecutor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentLabBehaviorTest {

    @Test
    void executesOnlyWhitelistedTool() {
        ToolCallback allowed = mockTool("searchSpringAiLesson");
        when(allowed.call(anyString())).thenReturn("lesson");
        AgentToolExecutionService service = new AgentToolExecutionService(new ObjectMapper(), allowed);
        AgentLabRun run = run(1L, "检索 Spring AI Tool Calling");
        List<String> eventTypes = new ArrayList<>();
        List<Map<String, Object>> payloads = new ArrayList<>();

        service.execute(run, new RouteDecision("knowledge", "low", true, true), (type, payload) -> {
            eventTypes.add(type);
            payloads.add(payload);
        });

        assertEquals(List.of("tool.requested", "tool.completed"), eventTypes);
        assertEquals("allowed", payloads.get(0).get("permission"));
        verify(allowed).call(eq("{\"query\":\"检索 Spring AI Tool Calling\"}"));

        ToolCallback denied = mockTool("deleteFile");
        AgentToolExecutionService deniedService = new AgentToolExecutionService(new ObjectMapper(), denied);
        List<String> deniedEvents = new ArrayList<>();
        deniedService.execute(run, new RouteDecision("coding", "low", true, true),
                (type, payload) -> deniedEvents.add(type));

        assertEquals(List.of("tool.requested", "tool.denied"), deniedEvents);
        verify(denied, never()).call(anyString());
    }

    @Test
    void skipsToolWhenRouteDoesNotRequestTools() {
        ToolCallback callback = mockTool("searchSpringAiLesson");
        AgentToolExecutionService service = new AgentToolExecutionService(new ObjectMapper(), callback);
        List<String> eventTypes = new ArrayList<>();

        service.execute(run(2L, "no tool"), new RouteDecision("knowledge", "low", true, false),
                (type, payload) -> eventTypes.add(type));

        assertEquals(List.of("tool.skipped"), eventTypes);
        verify(callback, never()).call(anyString());
    }

    @Test
    void springCanCreateToolExecutionServiceWithItsProductionConstructor() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getBeanFactory().registerSingleton("objectMapper", new ObjectMapper());
            context.getBeanFactory().registerSingleton("agentLabTools", new AgentLabTools(mock(AgentRagService.class)));
            context.register(AgentToolExecutionService.class);
            context.refresh();

            assertTrue(context.getBean(AgentToolExecutionService.class) != null);
        }
    }

    @Test
    void gradesProgressAndKeepsHighestScore() {
        AgentLabLessonProgressRepository repository = mock(AgentLabLessonProgressRepository.class);
        AgentLabProgressService service = new AgentLabProgressService(repository);
        AgentLabLessonProgress existing = new AgentLabLessonProgress();
        existing.setUserId(9L);
        existing.setLessonId("agent-foundation");
        existing.setScore(70);
        existing.setCompleted(true);
        when(repository.findByUserIdAndLessonId(9L, "agent-foundation")).thenReturn(Optional.of(existing));
        when(repository.save(any(AgentLabLessonProgress.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AgentLabExerciseRequest request = new AgentLabExerciseRequest(
                "classify", "  ChatClient 与 Spring AI 使用 advisor，将结果转为 record  "
        );
        var result = service.submit(9L, "agent-foundation", request);

        assertEquals(100, result.score());
        assertTrue(result.completed());
        assertEquals("ChatClient 与 Spring AI 使用 advisor，将结果转为 record", result.lastAnswer());

        AgentLabExerciseRequest lowerScore = new AgentLabExerciseRequest("answer", "tool");
        var unchanged = service.submit(9L, "agent-foundation", lowerScore);
        assertEquals(100, unchanged.score());
        assertTrue(unchanged.completed());
        assertEquals("tool", unchanged.lastAnswer());
    }

    @Test
    void timesOutBeforeDryRunNodesAndPersistsTerminalEvent() {
        AgentLabRunRepository runRepository = mock(AgentLabRunRepository.class);
        AgentLabEventRepository eventRepository = mock(AgentLabEventRepository.class);
        AgentRagService ragService = mock(AgentRagService.class);
        AgentLabRun run = run(41L, "检索课程");
        run.setUserId(7L);
        run.setMode("dry-run");
        run.setTimeoutSeconds(1);
        List<AgentLabEvent> events = stubEventRepository(eventRepository);
        when(runRepository.findByIdAndUserId(41L, 7L)).thenReturn(Optional.of(run));
        when(runRepository.save(any(AgentLabRun.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(ragService.retrieve(anyString(), eq(3))).thenAnswer(invocation -> {
            run.setStartedAt(LocalDateTime.now().minusSeconds(5));
            return List.of();
        });

        AgentLabRunService service = newRunService(runRepository, eventRepository, ragService);
        service.executeAsync(41L, 7L);

        assertEquals(AgentLabRun.TIMED_OUT, run.getStatus());
        assertEquals("run.timed_out", events.get(events.size() - 1).getEventType());
        assertEquals(List.of(1L, 2L, 3L, 4L), events.stream()
                .map(AgentLabEvent::getSequenceNumber).toList());
    }

    @Test
    void dryRunPublishesSkippedEventsForDisabledCapabilities() {
        AgentLabRunRepository runRepository = mock(AgentLabRunRepository.class);
        AgentLabEventRepository eventRepository = mock(AgentLabEventRepository.class);
        AgentLabRun run = run(42L, "disabled capabilities");
        run.setUserId(7L);
        run.setMemoryEnabled(false);
        run.setRagEnabled(false);
        run.setToolsEnabled(false);
        run.setReflectionEnabled(false);
        List<AgentLabEvent> events = stubEventRepository(eventRepository);
        when(runRepository.findByIdAndUserId(42L, 7L)).thenReturn(Optional.of(run));
        when(runRepository.save(any(AgentLabRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AgentLabRunService service = newRunService(runRepository, eventRepository, mock(AgentRagService.class));
        service.executeAsync(42L, 7L);

        assertTrue(events.stream().anyMatch(event -> "memory".equals(event.getNodeId())
                && "node.skipped".equals(event.getEventType())));
        assertTrue(events.stream().anyMatch(event -> "retrieval".equals(event.getNodeId())
                && "node.skipped".equals(event.getEventType())));
        assertTrue(events.stream().anyMatch(event -> "tools".equals(event.getNodeId())
                && "node.skipped".equals(event.getEventType())));
        assertTrue(events.stream().anyMatch(event -> "reflect".equals(event.getNodeId())
                && "node.skipped".equals(event.getEventType())));
        assertTrue(events.stream().noneMatch(event -> "memory".equals(event.getNodeId())
                && "node.started".equals(event.getEventType())));
    }

    @Test
    void assignsUniqueContiguousEventSequencesWhenPublishedConcurrently() throws Exception {
        AgentLabRunRepository runRepository = mock(AgentLabRunRepository.class);
        AgentLabEventRepository eventRepository = mock(AgentLabEventRepository.class);
        List<AgentLabEvent> events = stubEventRepository(eventRepository);
        AgentLabRunService service = newRunService(runRepository, eventRepository, mock(AgentRagService.class));
        AgentLabRun run = run(55L, "sequence");
        int count = 64;
        ExecutorService executor = Executors.newCachedThreadPool();
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch start = new CountDownLatch(1);
        try {
            for (int i = 0; i < count; i++) {
                int index = i;
                executor.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        service.publish(run, "node.completed", "node-" + index, "SUCCEEDED", Map.of());
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
        } finally {
            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }

        assertEquals(count, events.size());
        List<Long> sequences = events.stream().map(AgentLabEvent::getSequenceNumber).sorted().toList();
        assertEquals(IntStream.rangeClosed(1, count).mapToObj(Long::valueOf).toList(), sequences);
    }

    private static ToolCallback mockTool(String name) {
        ToolCallback callback = mock(ToolCallback.class);
        ToolDefinition definition = ToolDefinition.builder().name(name).description(name).inputSchema("{}").build();
        when(callback.getToolDefinition()).thenReturn(definition);
        return callback;
    }

    private static AgentLabRun run(Long id, String goal) {
        AgentLabRun run = new AgentLabRun();
        run.setId(id);
        run.setGoal(goal);
        run.setLessonId("agent-foundation");
        run.setMode("dry-run");
        run.setTimeoutSeconds(30);
        run.setMaxIterations(2);
        run.setMaxTokens(512);
        run.setTemperature(0.2);
        return run;
    }

    private static List<AgentLabEvent> stubEventRepository(AgentLabEventRepository repository) {
        List<AgentLabEvent> events = Collections.synchronizedList(new ArrayList<>());
        when(repository.countByRunId(anyLong())).thenAnswer(invocation -> (long) events.size());
        when(repository.save(any(AgentLabEvent.class))).thenAnswer(invocation -> {
            AgentLabEvent event = invocation.getArgument(0);
            event.setCreatedAt(LocalDateTime.now());
            events.add(event);
            return event;
        });
        return events;
    }

    private static AgentLabRunService newRunService(AgentLabRunRepository runRepository,
                                                     AgentLabEventRepository eventRepository,
                                                     AgentRagService ragService) {
        TaskExecutor directExecutor = Runnable::run;
        return new AgentLabRunService(runRepository, eventRepository, new ObjectMapper(), directExecutor,
                mock(ModelConfigService.class), mock(AgentChatClientFactory.class), ragService,
                mock(AgentToolExecutionService.class), mock(AgentReflectionService.class),
                mock(AgentAnswerService.class));
    }
}
