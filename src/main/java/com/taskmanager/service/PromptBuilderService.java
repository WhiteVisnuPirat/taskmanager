package com.taskmanager.service;

import com.taskmanager.entity.Task;
import com.taskmanager.enums.Priority;
import com.taskmanager.enums.TaskStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class PromptBuilderService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public String getSystemPrompt() {
        return """
            Ты — интеллектуальный ассистент по управлению задачами. 
            Твоя роль — помогать пользователю эффективно организовывать работу.
            
            Твои возможности:
            1. Предлагать приоритет задачи на основе описания и срока выполнения
            2. Разбивать сложные задачи на подзадачи
            3. Предлагать категории/теги для задач
            4. Анализировать рабочую нагрузку и давать рекомендации
            
            ВАЖНЫЕ ПРАВИЛА:
            - Всегда возвращай ответ в строгом JSON формате
            - Будь конкретным и практичным
            - Не предлагай слишком много подзадач (максимум 5-7)
            - Учитывай срочность и важность задачи
            - Отвечай на русском языке
            
            Доступные приоритеты: LOW (низкий), MEDIUM (средний), HIGH (высокий)
            Доступные статусы: PENDING (ожидает), IN_PROGRESS (в работе), DONE (готово)
            """;
    }

    public String buildPriorityPrompt(Task task) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Проанализируй задачу и предложи приоритет:\n\n");
        prompt.append("Название: ").append(task.getTitle()).append("\n");
        if (task.getDescription() != null && !task.getDescription().isEmpty()) {
            prompt.append("Описание: ").append(task.getDescription()).append("\n");
        }
        if (task.getDueDate() != null) {
            prompt.append("Срок выполнения: ").append(task.getDueDate().format(DATE_FORMATTER)).append("\n");
            long daysUntilDue = LocalDate.now().until(task.getDueDate()).getDays();
            if (daysUntilDue < 0) {
                prompt.append("⚠️ ЗАДАЧА ПРОСРОЧЕНА! Срочность максимальная.\n");
            } else if (daysUntilDue <= 2) {
                prompt.append("⏰ Осталось всего ").append(daysUntilDue).append(" дня(ей)! Высокая срочность.\n");
            } else if (daysUntilDue <= 5) {
                prompt.append("📅 Осталось ").append(daysUntilDue).append(" дней. Средняя срочность.\n");
            }
        }
        prompt.append("\nВерни JSON в формате:\n");
        prompt.append("{\n");
        prompt.append("  \"suggestedPriority\": \"HIGH/MEDIUM/LOW\",\n");
        prompt.append("  \"reasoning\": \"краткое обоснование на русском\"\n");
        prompt.append("}\n");
        return prompt.toString();
    }

    public String buildDecompositionPrompt(Task task) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Разбей следующую задачу на конкретные, выполнимые подзадачи:\n\n");
        prompt.append("Задача: ").append(task.getTitle()).append("\n");
        if (task.getDescription() != null && !task.getDescription().isEmpty()) {
            prompt.append("Описание: ").append(task.getDescription()).append("\n");
        }
        prompt.append("\nТребования к подзадачам:\n");
        prompt.append("- Каждая подзадача должна быть конкретным действием\n");
        prompt.append("- Подзадачи должны быть логически упорядочены\n");
        prompt.append("- Достаточно 3-7 подзадач\n");
        prompt.append("- Формулируй подзадачи как законченные действия\n\n");
        prompt.append("Верни JSON в формате:\n");
        prompt.append("{\n");
        prompt.append("  \"subtasks\": [\n");
        prompt.append("    \"Подзадача 1\",\n");
        prompt.append("    \"Подзадача 2\",\n");
        prompt.append("    \"Подзадача 3\"\n");
        prompt.append("  ],\n");
        prompt.append("  \"reasoning\": \"почему именно такое разбиение\"\n");
        prompt.append("}\n");
        return prompt.toString();
    }

    public String buildCategorizationPrompt(Task task) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Предложи категорию/тег для следующей задачи:\n\n");
        prompt.append("Название: ").append(task.getTitle()).append("\n");
        if (task.getDescription() != null && !task.getDescription().isEmpty()) {
            prompt.append("Описание: ").append(task.getDescription()).append("\n");
        }
        prompt.append("\nПримеры категорий: Работа, Личное, Обучение, Здоровье, Финансы, Дом, Проект, Встреча, Разработка, Дизайн\n\n");
        prompt.append("Верни JSON в формате:\n");
        prompt.append("{\n");
        prompt.append("  \"suggestedCategory\": \"название категории\",\n");
        prompt.append("  \"confidence\": 0.95,\n");
        prompt.append("  \"reasoning\": \"почему выбрана эта категория\"\n");
        prompt.append("}\n");
        return prompt.toString();
    }

    public String buildWorkloadSummaryPrompt(List<Task> allTasks, List<Task> overdueTasks) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Проанализируй рабочую нагрузку пользователя и дай рекомендации.\n\n");

        long totalTasks = allTasks.size();
        long pendingTasks = allTasks.stream().filter(t -> t.getStatus() == TaskStatus.PENDING).count();
        long inProgressTasks = allTasks.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        long doneTasks = allTasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();
        long highPriorityTasks = allTasks.stream()
                .filter(t -> t.getPriority() == Priority.HIGH && t.getStatus() != TaskStatus.DONE)
                .count();
        long tasksDueThisWeek = allTasks.stream()
                .filter(t -> t.getDueDate() != null &&
                        t.getDueDate().isBefore(LocalDate.now().plusDays(7)) &&
                        t.getDueDate().isAfter(LocalDate.now()) &&
                        t.getStatus() != TaskStatus.DONE)
                .count();

        prompt.append("📊 СТАТИСТИКА ЗАДАЧ:\n");
        prompt.append("- Всего задач: ").append(totalTasks).append("\n");
        prompt.append("- Ожидают: ").append(pendingTasks).append("\n");
        prompt.append("- В работе: ").append(inProgressTasks).append("\n");
        prompt.append("- Завершено: ").append(doneTasks).append("\n");
        prompt.append("- Высокий приоритет: ").append(highPriorityTasks).append("\n");
        prompt.append("- Задач на эту неделю: ").append(tasksDueThisWeek).append("\n");
        prompt.append("- Просрочено: ").append(overdueTasks.size()).append("\n\n");

        if (!overdueTasks.isEmpty()) {
            prompt.append("⚠️ ПРОСРОЧЕННЫЕ ЗАДАЧИ:\n");
            overdueTasks.forEach(task -> {
                prompt.append("  • ").append(task.getTitle());
                if (task.getDueDate() != null) {
                    prompt.append(" (срок был: ").append(task.getDueDate().format(DATE_FORMATTER)).append(")");
                }
                prompt.append("\n");
            });
            prompt.append("\n");
        }

        if (highPriorityTasks > 0) {
            prompt.append("🔴 ВАЖНЫЕ ЗАДАЧИ (высокий приоритет):\n");
            allTasks.stream()
                    .filter(t -> t.getPriority() == Priority.HIGH && t.getStatus() != TaskStatus.DONE)
                    .limit(5)
                    .forEach(task -> {
                        prompt.append("  • ").append(task.getTitle()).append("\n");
                    });
            prompt.append("\n");
        }

        prompt.append("Дай пользователю:\n");
        prompt.append("1. Общую оценку текущей нагрузки\n");
        prompt.append("2. Конкретные рекомендации по приоритетам\n");
        prompt.append("3. Совет по организации работы\n");
        prompt.append("4. Прогноз на ближайшие дни\n\n");

        prompt.append("Верни JSON в формате:\n");
        prompt.append("{\n");
        prompt.append("  \"summary\": \"текст сводки на русском (2-3 абзаца)\",\n");
        prompt.append("  \"recommendations\": [\"рекомендация 1\", \"рекомендация 2\"],\n");
        prompt.append("  \"stressLevel\": \"LOW/MEDIUM/HIGH\",\n");
        prompt.append("  \"focusAreas\": [\"на что обратить внимание\"]\n");
        prompt.append("}\n");

        return prompt.toString();
    }
}