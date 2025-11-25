/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */

package com.mycompany.mavenproject29;

/**
 *
 * @author Crown tech
 */

// Receiver Class
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TaskApp.java
 * 
 * Compile: javac TaskApp.java
 * Run:     java TaskApp
 *
 * Single-file example demonstrating:
 *  - SOLID: S, O, D (and supportive I/L)
 *  - GRASP patterns: Controller, Creator, Information Expert, Low Coupling, High Cohesion
 *
 * The program is a simple console Task Management System:
 *  - Add Task (normal or urgent)
 *  - List Tasks
 *  - Update Task title/description/status
 *  - Delete Task
 */

// =====================
// DOMAIN (Entity) LAYER
// =====================

/**
 * GRASP: Information Expert -> Task holds its own data (id, title, description, status).
 * SOLID: SRP -> Task is responsible only for storing task data and simple accessors.
 * LSP: Task is the base class; subclasses (e.g., UrgentTask) can replace Task.
 */
class Task {
    protected final int id;
    protected String title;
    protected String description;
    protected String status; // simple string for clarity: "TODO", "IN_PROGRESS", "DONE"

    public Task(int id, String title, String description) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.status = "TODO";
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getStatus() { return status; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return String.format("[%d] %s | %s | Status: %s", id, title, description, status);
    }
}

/**
 * Liskov Substitution (LSP) demonstration:
 * UrgentTask extends Task and can be used anywhere Task is expected.
 */
class UrgentTask extends Task {
    private final int priority; // extra property

    public UrgentTask(int id, String title, String description, int priority) {
        super(id, title, description);
        this.priority = priority;
        this.status = "IN_PROGRESS"; // maybe urgent tasks start in progress
    }

    public int getPriority() { return priority; }

    @Override
    public String toString() {
        return String.format("[%d] %s | %s | Status: %s | Priority: %d", id, title, description, status, priority);
    }
}

// =====================
// REPOSITORY (Persistence Abstraction)
// =====================

/**
 * Interface Segregation + Dependency Inversion:
 * ITaskRepository is an abstraction for storing and retrieving tasks.
 * High-level modules (services/controllers) depend on this abstraction.
 */
interface ITaskRepository {
    Task save(Task task);
    Optional<Task> findById(int id);
    List<Task> findAll();
    boolean deleteById(int id);
    void update(Task task);
}

/**
 * Pure Fabrication: InMemoryTaskRepository is a fabricated persistence class.
 * It keeps persistence separate (low coupling) from business logic.
 */
class InMemoryTaskRepository implements ITaskRepository {
    private final Map<Integer, Task> store = new LinkedHashMap<>();

    @Override
    public Task save(Task task) {
        store.put(task.getId(), task);
        return task;
    }

    @Override
    public Optional<Task> findById(int id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Task> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public boolean deleteById(int id) {
        return store.remove(id) != null;
    }

    @Override
    public void update(Task task) {
        // simple replace - for in-memory store this is sufficient
        store.put(task.getId(), task);
    }
}

// =====================
// SERVICE LAYER
// =====================

/**
 * ITaskService interface: small, focused interface (ISP).
 * Contains only methods needed by controllers.
 */
interface ITaskService {
    Task createTask(String title, String description);
    Task createUrgentTask(String title, String description, int priority);
    List<Task> listTasks();
    Optional<Task> getTask(int id);
    boolean updateTask(int id, String title, String description, String status);
    boolean deleteTask(int id);
}

/**
 * TaskService implements ITaskService.
 *
 * SOLID:
 *  - SRP: TaskService handles task-related business rules only.
 *  - OCP: The class can be extended (subclassed) to add features without modifying existing code.
 *  - DIP: TaskService depends on ITaskRepository abstraction (passed in constructor).
 */
class TaskService implements ITaskService {
    private final ITaskRepository repository;        // DIP: depends on interface
    private final AtomicInteger idGenerator = new AtomicInteger(0);

    // Creator (GRASP): TaskService is a good place to create Task objects (it knows what info is needed)
    public TaskService(ITaskRepository repository) {
        this.repository = repository;
    }

    @Override
    public Task createTask(String title, String description) {
        int id = idGenerator.incrementAndGet();
        Task t = new Task(id, title, description);
        return repository.save(t);
    }

    @Override
    public Task createUrgentTask(String title, String description, int priority) {
        int id = idGenerator.incrementAndGet();
        Task t = new UrgentTask(id, title, description, priority);
        return repository.save(t);
    }

    @Override
    public List<Task> listTasks() {
        return repository.findAll();
    }

    @Override
    public Optional<Task> getTask(int id) {
        return repository.findById(id);
    }

    @Override
    public boolean updateTask(int id, String title, String description, String status) {
        Optional<Task> maybe = repository.findById(id);
        if (maybe.isEmpty()) return false;
        Task t = maybe.get();
        if (title != null && !title.isBlank()) t.setTitle(title);
        if (description != null && !description.isBlank()) t.setDescription(description);
        if (status != null && !status.isBlank()) t.setStatus(status);
        repository.update(t);
        return true;
    }

    @Override
    public boolean deleteTask(int id) {
        return repository.deleteById(id);
    }
}

// Example of OCP in practice: extend TaskService to add new behavior without changing original class.
class TaskServiceWithSearch extends TaskService {
    public TaskServiceWithSearch(ITaskRepository repo) {
        super(repo);
    }

    // New feature added by extension (open for extension), original class not modified (closed for modification)
    public List<Task> searchByTitle(String keyword) {
        String k = keyword == null ? "" : keyword.toLowerCase();
        List<Task> result = new ArrayList<>();
        for (Task t : listTasks()) {
            if (t.getTitle().toLowerCase().contains(k)) result.add(t);
        }
        return result;
    }
}

// =====================
// CONTROLLER / UI LAYER (GRASP: Controller)
// =====================

/**
 * TaskController acts as the GRASP Controller: handles user input and delegates work to services.
 * It depends on the ITaskService abstraction (DIP) — not concrete implementations.
 *
 * SRP: Controller handles only UI and flow.
 * Low Coupling: Controller does not manage persistence or task creation details itself.
 */
class TaskController {
    private final ITaskService service;
    private final Scanner sc = new Scanner(System.in);

    public TaskController(ITaskService service) {
        this.service = service;
    }

    public void run() {
        while (true) {
            printMenu();
            String opt = sc.nextLine().trim();
            switch (opt) {
                case "1": createNormal(); break;
                case "2": createUrgent(); break;
                case "3": listAll(); break;
                case "4": update(); break;
                case "5": delete(); break;
                case "6": searchIfAvailable(); break;
                case "0": System.out.println("Bye!"); return;
                default: System.out.println("Unknown option. Try again."); break;
            }
        }
    }

    private void printMenu() {
        System.out.println("\n=== TASK MANAGER ===");
        System.out.println("1. Add Task");
        System.out.println("2. Add Urgent Task");
        System.out.println("3. List Tasks");
        System.out.println("4. Update Task");
        System.out.println("5. Delete Task");
        System.out.println("6. Search (only works if service is extended)");
        System.out.println("0. Exit");
        System.out.print("Choose: ");
    }

    // Creator (GRASP): controller gathers user input and delegates creation to service
    private void createNormal() {
        System.out.print("Title: ");
        String title = sc.nextLine();
        System.out.print("Description: ");
        String desc = sc.nextLine();
        Task t = service.createTask(title, desc);
        System.out.println("Created: " + t);
    }

    private void createUrgent() {
        System.out.print("Title: ");
        String title = sc.nextLine();
        System.out.print("Description: ");
        String desc = sc.nextLine();
        System.out.print("Priority (integer): ");
        int p = readInt();
        Task t = service.createUrgentTask(title, desc, p);
        System.out.println("Created Urgent: " + t);
    }

    private void listAll() {
        System.out.println("\n--- Tasks ---");
        List<Task> all = service.listTasks();
        if (all.isEmpty()) {
            System.out.println("No tasks.");
            return;
        }
        for (Task t : all) System.out.println(t);
    }

    private void update() {
        System.out.print("Task ID to update: ");
        int id = readInt();
        System.out.print("New title (leave blank to keep): ");
        String title = sc.nextLine();
        System.out.print("New description (leave blank to keep): ");
        String desc = sc.nextLine();
        System.out.print("New status (TODO/IN_PROGRESS/DONE, leave blank to keep): ");
        String status = sc.nextLine();
        boolean ok = service.updateTask(id,
                title.isBlank() ? null : title,
                desc.isBlank() ? null : desc,
                status.isBlank() ? null : status);
        System.out.println(ok ? "Updated." : "Task not found.");
    }

    private void delete() {
        System.out.print("Task ID to delete: ");
        int id = readInt();
        boolean ok = service.deleteTask(id);
        System.out.println(ok ? "Deleted." : "Task not found.");
    }

    // This demonstrates OCP: if the actual service supports search (via subclass), we can call it by casting.
    private void searchIfAvailable() {
        System.out.print("Keyword: ");
        String kw = sc.nextLine();
        // Try to use search feature if underlying service has it (demonstrates OCP by extension)
        if (service instanceof TaskServiceWithSearch s) {
            List<Task> found = s.searchByTitle(kw);
            System.out.println("Found " + found.size() + " results:");
            for (Task t : found) System.out.println(t);
        } else {
            System.out.println("Search not supported by current service implementation.");
        }
    }

    private int readInt() {
        while (true) {
            try {
                String line = sc.nextLine();
                return Integer.parseInt(line.trim());
            } catch (Exception e) {
                System.out.print("Please enter a valid integer: ");
            }
        }
    }
}

// =====================
// MAIN - wiring (DIP in action)
// =====================

/**
 * In main we wire concrete implementations but the controller & services work against abstractions.
 * This shows DIP: high-level modules depend on interfaces (ITaskService, ITaskRepository).
 */
public class TaskApp {
    public static void main(String[] args) {
        // choose repository implementation
        ITaskRepository repo = new InMemoryTaskRepository();

        // choose service implementation (we can swap to TaskServiceWithSearch without changing controller)
        ITaskService service = new TaskServiceWithSearch(repo); // demonstrates OCP & DIP

        // Controller depends on ITaskService (abstraction) -> DIP
        TaskController controller = new TaskController(service);

        // Start program (Controller pattern)
        controller.run();
    }
}

