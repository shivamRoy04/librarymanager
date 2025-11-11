/*
 * SmartLibraryManager.java
 * A single-file Java hands-on project demonstrating core Java skills suitable for submission
 * to recruiters (e.g., Cognizant) as a hands-on experience file.
 *
 * Features showcased:
 *  - Object Oriented Design (Book, User, Loan, Library)
 *  - Design patterns (Singleton, Factory, Strategy-like search)
 *  - Collections, Generics, Streams & Lambdas
 *  - Exception handling and custom exceptions
 *  - File I/O persistence (JSON-like manual serialization)
 *  - Concurrency (scheduled task to check overdue loans)
 *  - Clean CLI for demo and simple test dataset
 *
 * To compile: javac SmartLibraryManager.java
 * To run:     java SmartLibraryManager
 *
 * Author: Generated for hands-on submission
 */

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class SmartLibraryManager {

    public static void main(String[] args) {
        System.out.println("=== Smart Library Manager - Demo ===");
        Library lib = Library.getInstance();
        // load existing (if any)
        try {
            lib.loadFromFile("library_data.txt");
        } catch (IOException e) {
            System.out.println("No existing data loaded (first run) or load failed: " + e.getMessage());
        }

        // start background overdue checker
        lib.startOverdueChecker();

        // seed demo data
        SampleDataFactory.seedDemoData(lib);

        // CLI
        Scanner sc = new Scanner(System.in);
        outer: while (true) {
            printMenu();
            String choice = sc.nextLine().trim();
            try {
                switch (choice) {
                    case "1":
                        demoListBooks(lib);
                        break;
                    case "2":
                        demoAddBook(lib, sc);
                        break;
                    case "3":
                        demoSearch(lib, sc);
                        break;
                    case "4":
                        demoBorrow(lib, sc);
                        break;
                    case "5":
                        demoReturn(lib, sc);
                        break;
                    case "6":
                        demoOverdue(lib);
                        break;
                    case "7":
                        System.out.println("Saving data...");
                        lib.saveToFile("library_data.txt");
                        System.out.println("Saved. Exiting.");
                        break outer;
                    default:
                        System.out.println("Unknown option. Try again.");
                }
            } catch (LibraryException le) {
                System.out.println("Operation failed: " + le.getMessage());
            } catch (Exception e) {
                System.out.println("Unexpected error: " + e.getMessage());
                e.printStackTrace();
            }
        }
        sc.close();
        lib.shutdown();
    }

    private static void printMenu() {
        System.out.println("\nChoose an action:\n1) List books\n2) Add book\n3) Search books\n4) Borrow book\n5) Return book\n6) List overdue loans\n7) Save & Exit");
        System.out.print("> ");
    }

    private static void demoListBooks(Library lib) {
        System.out.println("All books (sorted by title):");
        lib.listAllBooks().stream()
                .sorted(Comparator.comparing(Book::getTitle))
                .forEach(b -> System.out.println(b));
    }

    private static void demoAddBook(Library lib, Scanner sc) throws LibraryException {
        System.out.print("Title: ");
        String title = sc.nextLine().trim();
        System.out.print("Author: ");
        String author = sc.nextLine().trim();
        System.out.print("Year: ");
        int year = Integer.parseInt(sc.nextLine().trim());
        System.out.print("Tags (comma separated): ");
        String[] tags = sc.nextLine().split(",");
        Book b = new Book(title, author, year);
        for (String t : tags) if (!t.isBlank()) b.addTag(t.trim());
        lib.addBook(b);
        System.out.println("Book added. ID=" + b.getId());
    }

    private static void demoSearch(Library lib, Scanner sc) {
        System.out.println("Search by:\n a) title contains\n b) author contains\n c) tag\n d) advanced (lambda)");
        System.out.print("choice> ");
        String c = sc.nextLine().trim();
        List<Book> res = new ArrayList<>();
        switch (c) {
            case "a":
                System.out.print("title keyword> ");
                String tk = sc.nextLine();
                res = lib.search(b -> b.getTitle().toLowerCase().contains(tk.toLowerCase()));
                break;
            case "b":
                System.out.print("author keyword> ");
                String ak = sc.nextLine();
                res = lib.search(b -> b.getAuthor().toLowerCase().contains(ak.toLowerCase()));
                break;
            case "c":
                System.out.print("tag> ");
                String tag = sc.nextLine();
                res = lib.search(b -> b.getTags().contains(tag));
                break;
            case "d":
                // sample compound predicate
                System.out.print("min year> ");
                int minYear = Integer.parseInt(sc.nextLine());
                Predicate<Book> predicate = b -> b.getYear() >= minYear && b.getTags().contains("programming");
                res = lib.search(predicate);
                break;
            default:
                System.out.println("Invalid choice");
        }
        if (res.isEmpty()) System.out.println("No results.");
        else res.forEach(System.out::println);
    }

    private static void demoBorrow(Library lib, Scanner sc) throws LibraryException {
        System.out.print("User name: ");
        String uname = sc.nextLine().trim();
        User user = lib.findOrCreateUser(uname);
        System.out.print("Book ID to borrow: ");
        int id = Integer.parseInt(sc.nextLine().trim());
        lib.borrowBook(user.getId(), id, 14); // 14-day loan
        System.out.println("Borrowed. Check loans for user: " + user.getName());
        lib.listLoansForUser(user.getId()).forEach(System.out::println);
    }

    private static void demoReturn(Library lib, Scanner sc) throws LibraryException {
        System.out.print("Loan ID to return: ");
        int lid = Integer.parseInt(sc.nextLine().trim());
        lib.returnBook(lid);
        System.out.println("Returned loan " + lid);
    }

    private static void demoOverdue(Library lib) {
        System.out.println("Overdue loans:");
        lib.getOverdueLoans().forEach(System.out::println);
    }

    // ------------------------- Domain classes and Library below -------------------------

    /** Simple ID generator util */
    static class IdGen {
        private static int counter = 1000;
        public static synchronized int next() { return counter++; }
    }

    /** Book model */
    static class Book {
        private final int id;
        private final String title;
        private final String author;
        private final int year;
        private final List<String> tags = new ArrayList<>();
        private boolean available = true;

        public Book(String title, String author, int year) {
            this.id = IdGen.next();
            this.title = title;
            this.author = author;
            this.year = year;
        }

        public int getId() { return id; }
        public String getTitle() { return title; }
        public String getAuthor() { return author; }
        public int getYear() { return year; }
        public List<String> getTags() { return tags; }
        public boolean isAvailable() { return available; }
        public void setAvailable(boolean a) { this.available = a; }
        public void addTag(String t) { tags.add(t.toLowerCase()); }

        @Override
        public String toString() {
            return String.format("[B:%d] %s by %s (%d) %s", id, title, author, year, available ? "(available)" : "(loaned)");
        }
    }

    /** User model */
    static class User {
        private final int id;
        private final String name;

        public User(String name) { this.id = IdGen.next(); this.name = name; }
        public int getId() { return id; }
        public String getName() { return name; }
        @Override public String toString() { return String.format("[U:%d] %s", id, name); }
    }

    /** Loan model */
    static class Loan {
        private final int id;
        private final int userId;
        private final int bookId;
        private final LocalDate borrowedOn;
        private final LocalDate dueOn;
        private boolean returned = false;

        public Loan(int userId, int bookId, int days) {
            this.id = IdGen.next();
            this.userId = userId;
            this.bookId = bookId;
            this.borrowedOn = LocalDate.now();
            this.dueOn = borrowedOn.plusDays(days);
        }

        public int getId() { return id; }
        public int getUserId() { return userId; }
        public int getBookId() { return bookId; }
        public LocalDate getDueOn() { return dueOn; }
        public boolean isReturned() { return returned; }
        public void markReturned() { this.returned = true; }

        public boolean isOverdue() { return !returned && LocalDate.now().isAfter(dueOn); }

        @Override public String toString() {
            return String.format("[L:%d] Book=%d User=%d borrowed=%s due=%s %s",
                    id, bookId, userId, borrowedOn.format(DateTimeFormatter.ISO_DATE), dueOn.format(DateTimeFormatter.ISO_DATE), returned ? "(returned)" : "");
        }
    }

    // Custom exceptions
    static class LibraryException extends Exception { public LibraryException(String m){ super(m);} }
    static class BookNotFoundException extends LibraryException { public BookNotFoundException(String m){ super(m);} }
    static class BookUnavailableException extends LibraryException { public BookUnavailableException(String m){ super(m);} }
    static class LoanNotFoundException extends LibraryException { public LoanNotFoundException(String m){ super(m);} }

    /** Library - Singleton pattern */
    static class Library {
        private final Map<Integer, Book> books = new HashMap<>();
        private final Map<Integer, User> users = new HashMap<>();
        private final Map<Integer, Loan> loans = new HashMap<>();

        private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        private static final Library INSTANCE = new Library();
        private Library() {}
        public static Library getInstance(){ return INSTANCE; }

        // CRUD-ish
        public void addBook(Book b) { books.put(b.getId(), b); }
        public Collection<Book> listAllBooks() { return books.values(); }
        public Optional<Book> getBook(int id){ return Optional.ofNullable(books.get(id)); }

        public User findOrCreateUser(String name){
            Optional<User> u = users.values().stream().filter(x -> x.getName().equalsIgnoreCase(name)).findFirst();
            if (u.isPresent()) return u.get();
            User nu = new User(name);
            users.put(nu.getId(), nu);
            return nu;
        }

        public List<Book> search(Predicate<Book> p){
            return books.values().stream().filter(p).collect(Collectors.toList());
        }

        public void borrowBook(int userId, int bookId, int days) throws LibraryException {
            Book b = books.get(bookId);
            if (b == null) throw new BookNotFoundException("Book id=" + bookId);
            if (!b.isAvailable()) throw new BookUnavailableException("Book id=" + bookId + " already borrowed");
            if (!users.containsKey(userId)) throw new LibraryException("Unknown user id=" + userId);
            b.setAvailable(false);
            Loan loan = new Loan(userId, bookId, days);
            loans.put(loan.getId(), loan);
        }

        public void returnBook(int loanId) throws LibraryException {
            Loan loan = loans.get(loanId);
            if (loan == null) throw new LoanNotFoundException("Loan id=" + loanId);
            if (loan.isReturned()) throw new LibraryException("Loan already returned");
            loan.markReturned();
            Book b = books.get(loan.getBookId());
            if (b != null) b.setAvailable(true);
        }

        public List<Loan> getOverdueLoans(){
            return loans.values().stream().filter(Loan::isOverdue).collect(Collectors.toList());
        }

        public List<Loan> listLoansForUser(int userId){
            return loans.values().stream().filter(l -> l.getUserId() == userId).collect(Collectors.toList());
        }

        // persistence (very small, human-readable)
        public void saveToFile(String filename) {
            StringBuilder sb = new StringBuilder();
            sb.append("#BOOKS\n");
            for (Book b : books.values()) {
                sb.append(escape(b.getId() + "|" + b.getTitle() + "|" + b.getAuthor() + "|" + b.getYear() + "|" + b.isAvailable() + "|" + String.join(";", b.getTags())) + "\n");
            }
            sb.append("#USERS\n");
            for (User u : users.values()) sb.append(escape(u.getId() + "|" + u.getName()) + "\n");
            sb.append("#LOANS\n");
            for (Loan l : loans.values()) sb.append(escape(l.getId() + "|" + l.getUserId() + "|" + l.getBookId() + "|" + l.getDueOn().format(DateTimeFormatter.ISO_DATE) + "|" + l.isReturned()) + "\n");
            try {
                Files.writeString(Path.of(filename), sb.toString(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                System.out.println("Failed to save: " + e.getMessage());
            }
        }

        public void loadFromFile(String filename) throws IOException {
            Path p = Path.of(filename);
            if (!Files.exists(p)) throw new IOException("File not found");
            List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            String section = "";
            books.clear(); users.clear(); loans.clear();
            for (String raw : lines) {
                if (raw.startsWith("#")) { section = raw; continue; }
                String line = unescape(raw);
                if (section.equalsIgnoreCase("#BOOKS")) {
                    String[] parts = line.split("\\|", -1);
                    int id = Integer.parseInt(parts[0]);
                    Book b = new Book(parts[1], parts[2], Integer.parseInt(parts[3]));
                    // fix id (IdGen will advance but we want original id preserved)
                    // hack: set private counter indirectly by creating dummy ids
                    while (IdGen.next() <= id) {}
                    b.setAvailable(Boolean.parseBoolean(parts[4]));
                    if (!parts[5].isEmpty()) for (String t : parts[5].split(";")) b.addTag(t);
                    books.put(b.getId(), b);
                } else if (section.equalsIgnoreCase("#USERS")) {
                    String[] parts = line.split("\\|", -1);
                    int id = Integer.parseInt(parts[0]);
                    User u = new User(parts[1]);
                    while (IdGen.next() <= id) {}
                    users.put(u.getId(), u);
                } else if (section.equalsIgnoreCase("#LOANS")) {
                    String[] parts = line.split("\\|", -1);
                    int lid = Integer.parseInt(parts[0]);
                    int uid = Integer.parseInt(parts[1]);
                    int bid = Integer.parseInt(parts[2]);
                    LocalDate due = LocalDate.parse(parts[3]);
                    boolean ret = Boolean.parseBoolean(parts[4]);
                    // recreate loan object approximate (borrowedOn not preserved), keep due
                    Loan l = new Loan(uid, bid, (int)Duration.between(LocalDate.now().atStartOfDay(), due.atStartOfDay()).toDays());
                    while (IdGen.next() <= lid) {}
                    if (ret) l.markReturned();
                    loans.put(l.getId(), l);
                }
            }
        }

        private static String escape(String s) { return s.replace("\\n","\\\n"); }
        private static String unescape(String s) { return s.replace("\\\n","\\n"); }

        // background overdue checker
        public void startOverdueChecker() {
            scheduler.scheduleAtFixedRate(() -> {
                List<Loan> overdue = getOverdueLoans();
                if (!overdue.isEmpty()) {
                    System.out.println("[Background] Found " + overdue.size() + " overdue loans:");
                    overdue.stream().limit(5).forEach(l -> System.out.println("  " + l));
                }
            }, 10, 30, TimeUnit.SECONDS);
        }

        public void shutdown(){
            scheduler.shutdownNow();
        }
    }

    // Factory for sample data
    static class SampleDataFactory {
        public static void seedDemoData(Library lib){
            if (!lib.listAllBooks().isEmpty()) return; // don't reseed
            Book b1 = new Book("Effective Java", "Joshua Bloch", 2018); b1.addTag("programming"); b1.addTag("java");
            Book b2 = new Book("Clean Code", "Robert C. Martin", 2008); b2.addTag("programming");
            Book b3 = new Book("Design Patterns", "Gang of Four", 1994); b3.addTag("design"); b3.addTag("patterns");
            Book b4 = new Book("Algorithms", "Sedgewick", 2011); b4.addTag("algorithms");
            lib.addBook(b1); lib.addBook(b2); lib.addBook(b3); lib.addBook(b4);
            User u = lib.findOrCreateUser("Alice");
            try { lib.borrowBook(u.getId(), b2.getId(), 7); } catch (LibraryException ignore) {}
        }
    }

}
