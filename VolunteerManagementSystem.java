
import java.sql.*;
import java.util.*;

// =================================================================
// 1. INTERFACES (Polymorphism & Abstraction)
// =================================================================
interface ManagerInterface<T> {
    void add(T item) throws Exception;
    T get(int id) throws Exception;
    List<T> getAll() throws Exception;
}

// =================================================================
// 2. CUSTOM EXCEPTIONS (Exception Handling)
// =================================================================
class DataAccessException extends Exception {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}

class VolunteerNotFoundException extends Exception {
    public VolunteerNotFoundException(int id) {
        super("Volunteer with ID " + id + " not found.");
    }
}

// =================================================================
// 3. BASE CLASS (Inheritance)
// =================================================================
class Person {
    protected int id;
    protected String name;
    protected String email;

    public Person(int id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
    }

    // Polymorphism: Common method to display basic info
    public void displayInfo() {
        System.out.println("ID: " + id + ", Name: " + name + ", Email: " + email);
    }
    
    // Getters and Setters
    public int getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public void setId(int id) { this.id = id; }
}

// =================================================================
// 4. MODEL CLASSES (Inheritance & Data Structure)
// =================================================================
class Volunteer extends Person {
    private String skills;
    private boolean isAvailable;

    public Volunteer(int id, String name, String email, String skills, boolean isAvailable) {
        super(id, name, email);
        this.skills = skills;
        this.isAvailable = isAvailable;
    }

    // Overriding the displayInfo method (Polymorphism)
    @Override
    public void displayInfo() {
        super.displayInfo();
        System.out.println("   Skills: " + skills + ", Available: " + isAvailable);
    }
    
    // Getters and Setters
    public String getSkills() { return skills; }
    public boolean isAvailable() { return isAvailable; }
    public void setAvailable(boolean isAvailable) { this.isAvailable = isAvailable; }
}

class Project {
    private int id;
    private String title;
    private String requiredSkills;
    // Collections & Generics: List to hold assigned volunteers
    private List<Volunteer> assignedVolunteers; 

    public Project(int id, String title, String requiredSkills) {
        this.id = id;
        this.title = title;
        this.requiredSkills = requiredSkills;
        this.assignedVolunteers = new ArrayList<>();
    }

    public void addAssignedVolunteer(Volunteer volunteer) {
        this.assignedVolunteers.add(volunteer);
    }
 
    // Getters and Setters
    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getRequiredSkills() { return requiredSkills; }
    public List<Volunteer> getAssignedVolunteers() { return assignedVolunteers; }
    public void setId(int id) { // FIX: Required for JDBC ID assignment
        this.id = id; 
    }
}

// =================================================================
// 5. DATABASE OPERATIONS CLASS (JDBC & Classes for DB Operations)
// =================================================================
class DBManager implements ManagerInterface<Volunteer> {
    
    // DB Configuration (Change these credentials)
    private static final String DB_URL = "jdbc:mysql://localhost:3306/volunteer_db?useSSL=false&allowPublicKeyRetrieval=true";
    private static final String USER = "root";             
    private static final String PASS = "Thakur@5880";
    private final Object lock = new Object(); // Lock for synchronization

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, USER, PASS);
    }

    // Setup tables if they don't exist
    public void setupDatabase() {
        String createVolunteerTable = "CREATE TABLE IF NOT EXISTS volunteers (" +
                                      "id INT PRIMARY KEY AUTO_INCREMENT," +
                                      "name VARCHAR(100) NOT NULL," +
                                      "email VARCHAR(100) UNIQUE NOT NULL," +
                                      "skills VARCHAR(255)," +
                                      "is_available BOOLEAN NOT NULL DEFAULT TRUE" +
                                      ")";
        
        String createProjectTable = "CREATE TABLE IF NOT EXISTS projects (" +
                                      "id INT PRIMARY KEY AUTO_INCREMENT," +
                                      "title VARCHAR(100) NOT NULL," +
                                      "required_skills VARCHAR(255)" +
                                      ")";
        
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createVolunteerTable);
            stmt.execute(createProjectTable);
            System.out.println("Database setup complete: tables checked/created.");
        } catch (SQLException e) {
            System.err.println("Database setup failed: Check if MySQL is running and DB 'volunteer_db' exists.");
            System.err.println("SQL Error: " + e.getMessage());
        }
    }
    
    @Override
    public void add(Volunteer volunteer) throws DataAccessException {
        String sql = "INSERT INTO volunteers (name, email, skills, is_available) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            pstmt.setString(1, volunteer.getName());
            pstmt.setString(2, volunteer.getEmail());
            pstmt.setString(3, volunteer.getSkills());
            pstmt.setBoolean(4, volunteer.isAvailable());

            int affectedRows = pstmt.executeUpdate();
            if (affectedRows == 0) {
                throw new SQLException("Creating volunteer failed, no rows affected.");
            }

            try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    volunteer.setId(generatedKeys.getInt(1));
                } else {
                    throw new SQLException("Creating volunteer failed, no ID obtained.");
                }
            }
            
        } catch (SQLException e) {
            throw new DataAccessException("Failed to add volunteer to database.", e); 
        }
    }

    @Override
    public Volunteer get(int id) throws VolunteerNotFoundException, DataAccessException {
        String sql = "SELECT * FROM volunteers WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new Volunteer(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getString("skills"),
                        rs.getBoolean("is_available")
                    );
                } else {
                    throw new VolunteerNotFoundException(id); 
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to retrieve volunteer from database.", e);
        }
    }

    @Override
    public List<Volunteer> getAll() throws DataAccessException {
        List<Volunteer> volunteers = new ArrayList<>();
        String sql = "SELECT * FROM volunteers";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                volunteers.add(new Volunteer(
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("email"),
                    rs.getString("skills"),
                    rs.getBoolean("is_available")
                ));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to retrieve all volunteers.", e);
        }
        return volunteers;
    }
    
    // Update availability
    public void updateVolunteerAvailability(int id, boolean isAvailable) throws DataAccessException {
        String sql = "UPDATE volunteers SET is_available = ? WHERE id = ?";
        try (Connection conn = getConnection();
              PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            // Multithreading & Synchronization (4 Marks): Ensure update is atomic
            synchronized (lock) { 
                pstmt.setBoolean(1, isAvailable);
                pstmt.setInt(2, id);
                pstmt.executeUpdate();
                System.out.println(Thread.currentThread().getName() + " [DB_OP] Volunteer ID " + id + " availability updated to: " + isAvailable);
            }
            
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update volunteer availability.", e);
        }
    }

    // Simple project adder for demonstration
    public void addProject(Project project) throws DataAccessException {
        String sql = "INSERT INTO projects (title, required_skills) VALUES (?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            pstmt.setString(1, project.getTitle());
            pstmt.setString(2, project.getRequiredSkills());
            
            pstmt.executeUpdate();
            
            try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    project.setId(generatedKeys.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to add project to database.", e);
         }
    }
}

// =================================================================
// 6. MAIN APPLICATION CLASS (Must match file name: VolunteerManagementSystem)
// =================================================================
public class VolunteerManagementSystem { 
    
    public static void main(String[] args) {
        System.out.println("Volunteer Management System with OOP, JDBC, and Concurrency Demo\n");
        
        DBManager dbManager = new DBManager();
        dbManager.setupDatabase();
        
        try {
            // --- 1. JDBC and OOP Demo (Volunteer Creation) ---
            System.out.println("--- 1. Adding Volunteers to DB (JDBC) ---");
            Volunteer v1 = new Volunteer(0, "Alice Jones", "alice@example.com", "Java, SQL", true);
            Volunteer v2 = new Volunteer(0, "Bob Smith", "bob@example.com", "Testing, Documentation", true);

            dbManager.add(v1); 
            dbManager.add(v2);
            System.out.println("Added: " + v1.getName() + " (ID: " + v1.getId() + ")");
            System.out.println("Added: " + v2.getName() + " (ID: " + v2.getId() + ")");

            // --- 2. Project Creation (Collections) ---
            Project p1 = new Project(0, "Backend API Dev", "Java, SQL");
            dbManager.addProject(p1);
            System.out.println("\n--- 2. Adding Project ---");
            System.out.println("Project: " + p1.getTitle() + " (ID: " + p1.getId() + ", Required: " + p1.getRequiredSkills() + ")");
            
            // --- 3. Polymorphism & Collections Demo ---
            System.out.println("\n--- 3. Polymorphism (Display Info) & Collections (List All) ---");
            List<Volunteer> allVolunteers = dbManager.getAll();
            allVolunteers.forEach(Volunteer::displayInfo); 

            // --- 4. Exception Handling Demo ---
            System.out.println("\n--- 4. Exception Handling Demo ---");
            try {
                dbManager.get(99999); 
            } catch (VolunteerNotFoundException e) {
                System.out.println("Exception Caught: " + e.getMessage()); 
            } catch (DataAccessException e) {
                System.err.println("DB Access Error: " + e.getMessage());
            }

            // --- 5. Multithreading & Synchronization Demo ---
            System.out.println("\n--- 5. Multithreading & Synchronization Demo ---");
            Runnable assignmentTask = () -> {
                try {
                    // Task: Attempt to set Alice's availability to false
                    dbManager.updateVolunteerAvailability(v1.getId(), false); 
                    System.out.println(Thread.currentThread().getName() + " finished assignment logic.");
                } catch (DataAccessException e) {
                    System.err.println("Thread Error: " + e.getMessage());
                }
            };
            
            Thread t1 = new Thread(assignmentTask, "Assigner-Thread-1");
            Thread t2 = new Thread(assignmentTask, "Assigner-Thread-2");
            
            t1.start();
            t2.start();
            
            // Wait for both threads to complete
            t1.join();
            t2.join();
            
            // Final check
            Volunteer finalAlice = dbManager.get(v1.getId());
            System.out.println("\n--- Final Status Check (ID: " + finalAlice.getId() + ") ---");
            finalAlice.displayInfo();
            
        } catch (Exception e) {
            System.err.println("An unrecoverable application error occurred: " + e.getMessage());
            e.printStackTrace();
        }
    }
}