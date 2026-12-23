# LIBRIX: Library Management System

Hasan Yassin

Technical project report — V1.3

## Executive summary

LIBRIX is a local Java application for registering library materials and members, managing loans, and reviewing borrowing activity. It began as the required CSC310/CSC310L console implementation and evolved through persistent domain storage, a graphical desktop workspace and additional lending features. The final source version, V1.3, retains the original academic program while adding XML snapshots, loan ownership and due dates, search, local sign-in, visual reports, recommendations, ratings and late-fee calculations. It was compiled and tested on Windows 11 with JDK 25.0.2. The V1.3 regression suite passed 424 automated checks, the nine-line console output matched the expected fixture, and the Windows Swing workflow test passed. A historical runtime-bundled Windows executable was also launch-tested. The published lightweight V1.3 release uses a source-controlled launcher and an installed JDK 25 or newer.

## Background and requirements

The academic design illustrates the relationship between object-oriented modeling and real application workflows. A small library needs to identify members and catalog items, protect availability rules, and retrieve historical lending information. The original system models the required operations with Java classes, an interface and fixed-capacity arrays. Later milestones address loss of data between runs, ownership of active loans, deadlines, interface accessibility and reporting. The extended application deliberately uses local storage and one librarian account, suitable for a demonstration and small standalone workspace.

The core implementation goals were to demonstrate encapsulation, inheritance, polymorphism and interface-based abstraction, maintain a coherent transaction state, and preserve the original console demonstration while introducing new features. Extended objectives were to persist library data safely, expose operations through a Swing interface, and provide inspectable recommendation and fee calculations.

## Development environment and system requirements

The code is standard Java with JDK 25. Swing and AWT provide desktop controls and custom component styling. Java standard-library XML, security, file I/O, time and image facilities provide the domain persistence and local supporting services. PowerShell is supplied as a source launch entry point. IntelliJ was used during development. There are no third-party Java runtime dependencies and the Swing application requires a graphical desktop.

The published Windows executable package and normal source builds require JDK 25 or newer. A separately preserved historical portable archive included a trimmed Java runtime and could start without an installed Java runtime. Catalog records and preferences are local files. The sample workspace initializes independently with fictional members, book titles and cover art drawn by Java code.

## V1.0: Academic system design

The initial implementation consists of seven Java types. `Member` encapsulates names and a separately generated member ID. `Transaction` defines borrow and return methods. The concrete `LibraryItem` implements that interface and retains item title, identity and availability. `Book` extends it with an author, and `Magazine` extends it with an issue date. Both override the description behavior. `Library` owns fixed-capacity member and item arrays, tracks the occupied entries, performs lookup and coordinates item operations. `Demo` supplies the required console scenario.

Each type illustrates a specific object-oriented principle. Private fields and guarded operations encapsulate mutable availability and identity. Inheritance shares behavior between the two item subclasses. Polymorphic descriptions are dispatched when the library prints a catalog containing both subclasses. The `Transaction` interface abstracts the operations that the item implementation provides. Member and item identities use distinct sequential counters.

A registration validates null values, duplicate IDs and remaining array capacity. Searches iterate over the occupied array prefix, requiring linear time in the number of entries. Borrowing checks that the member and item exist and delegates the state transition to the item. A repeat borrow or invalid return is rejected. V1.0 tracks availability, while the ownership relation between members and specific loans arrived in V1.1.

The original console demonstration creates two members, a book and a magazine, borrows and returns the book, and prints the resulting collection. Its nine-line output is preserved as a regression fixture. The independent V1.0 artifacts include the source and the original test runners in the repository's `versions/V1.0` directory.

## V1.1: Persistence and coordinated loan state

V1.1 introduces `LibrarySnapshot`, `XmlLibraryStorage` and `Loan` while preserving the academic classes and entry point. XML snapshots persist identity state, items, members and transaction records. Restoring monotonic next-ID counters protects identity from reuse after deletion or reload. Loading validates a detached representation before constructing the domain state. The storage format evolved to include dated loan records, deadline rules and historical references as successive schemas.

A managed item has a registered owner and its availability changes only through coordinated library operations. Borrowing creates an active `Loan` with member ID, item ID, actual timestamp and identifying textual snapshots. Returning validates the recorded borrower and completes the loan. Failed transitions restore prior item state. Editing item and member data leaves historical information intact. Deletion is allowed after a loan closes, and completed history preserves references to the earlier identity.

Deadlines initially default to seven calendar days in the Asia/Beirut time zone. The relevant due date and borrowing period are captured on the individual loan. The due day remains valid through the end of that local date. Older schemas that did not record a due date load without an invented deadline. The resulting domain model supports an accurate display of current, overdue and completed loans within the application rules.

## V1.2: Swing desktop integration

V1.2 brings the domain service into a single Swing window with an initial local sign-in gate and navigation for catalog, members, loans, reports and settings. `LibrixApp` uses shared domain methods and refreshes views after successful operations. The `PremiumStyle` class supplies custom light and dark component styling. Background disk work is scheduled through SwingWorker and UI updates return to the event dispatch thread. The original console entry point remains available.

Catalog cards expose search, book and magazine editing, categories and optional covers. The member screen exposes membership operations and active loans. The loan screen uses the domain validation for borrowing and returning. Reports export UTF-8 CSV for offline review. Appearance settings persist independently of library XML, and the app offers explicit file saving, loading and backup selection.

The local account uses PBKDF2-HMAC-SHA256 with 600,000 rounds, a random 16-byte salt and a 256-bit derived hash. The application compares derived hashes using `MessageDigest.isEqual`. A password in plaintext is never stored by the account service. The account gates access through the local GUI. Direct XML access depends on filesystem permissions. Cover handling checks file size and decoded dimensions, scales images to at most 1200 by 1200 pixels, and associates images with the selected XML file path and item ID. CSV export quotes fields and protects formula-like text cells.

## V1.3: Lending workflow and derived analytics

The dashboard derives five counters from the open library, including available items and overdue loans. The chart groups borrow events across the latest seven Beirut dates, including returns in lending history. The dashboard refreshes after library changes and periodically when displayed.

Batch borrowing accepts distinct registered and available items while enforcing a total of three active loans per member. The batch is checked before mutation. If a transition fails, the domain restores changes already applied in the batch. The borrowing-period selector supports 5, 7, 10, 12, 16, 20 and 25 days for future loans. Existing loans retain their original deadline.

`BookRecommendations` provides inspectable deterministic recommendations. It aggregates a member's category and author counts from the catalog metadata associated with borrowing history and computes item popularity from loan events. Candidates are limited to available books that the member has never borrowed. The relevance score is twice the matching category count plus the matching author count. Popularity, normalized title and ID break ties. At most six suggestions are shown with explanatory reasons. Optional one-to-five-star ratings may be recorded after a returned book. Catalog averages exclude skipped ratings, and the completed loan retains its rating.

The late-fee calculation uses a recorded due date and a calendar-date difference in the loan's deadline zone. Each late day is 10,000 LBP, capped at 100,000 LBP per loan. The due date itself incurs no fee. Active loan amounts use the current assessment date, and completed amounts use the actual return date. The application only calculates the amount and does not collect payments. Older loans with unknown deadlines display an unknown fee.

## Storage design and integrity

V1.3 writes XML schema 6 and supports loading schemas 1 to 5, including legacy records without ratings. `XmlLibraryStorage` applies a 5 MiB size limit, prevents DOCTYPE and external-entity expansion, disables external DTD and schema access, and validates layout and referential relationships before restoring a library. It can preserve valid prior XML bytes in a backup through an explicit save operation. Temporary sibling files are moved atomically on supported filesystems. The primary and backup moves are separate, so the implementation has no cross-file atomic transaction guarantee.

Loan invariants and historical snapshots are distinct from the GUI. This permits independent core testing and avoids encoding borrower eligibility in buttons alone. `DesktopFiles` deals with account, theme, image and CSV settings. The core domain operates on the shared model and the current XML snapshot. The UI coordinates both through dedicated operations and visibly signals unsaved changes.

## Build and Windows executable packaging

The source is compiled using the JDK 25 command-line compiler with UTF-8 encoding and lint diagnostics. `library.Demo` runs the console entry point and `library.ui.LibrixApp` starts the desktop application. The supplied PowerShell script compiles and runs the desktop entry point. Each historical version is an independent source snapshot with the same package names and must be built separately.

The historical V1.3 portable archive includes a Windows executable, the JAR, a trimmed Java runtime with its legal notices and start instructions. Launching the archive from a different working directory with isolated local app data and Java excluded from PATH confirmed that the bundled runtime creates the LIBRIX window. In the portfolio verification, all 62 V1.3 application class entries inside the JAR matched the corresponding fresh-build class files byte for byte. The native launcher is unsigned, and its original source and the supplementary Java launcher source were absent from the retained source folders. The archive's specific hash and packaging limitations are recorded in the build guide. For public distribution, a fresh lightweight package was assembled using source-controlled C# launcher and PowerShell packaging scripts. It contains the tested application JAR, launcher, source and build instructions. All 62 application classes matched the verified build. The extracted executable launched using both JAVA_HOME and PATH with isolated account data. The published v1.3.0 ZIP requires an installed JDK 25 or newer, and its public download matched the locally verified SHA-256 checksum.

## Testing and results

The final regression was run on Windows 11 with JDK 25.0.2. Compilation of the current source and tests with all lint diagnostics completed successfully. Tests were run with isolated data directories, including an explicit Java temporary directory for tests requiring atomic replacement after the default environment temp location rejected the move.

| Suite | Passing checks |
| --- | ---: |
| Phase 1: class model | 44 |
| Phase 2: backend and availability | 66 |
| XML storage write/read | 50 |
| Loan ownership and history | 51 |
| Deadlines | 42 |
| Maintenance | 32 |
| Desktop backend/files | 53 |
| Batch borrowing | 26 |
| Recommendations | 22 |
| Ratings | 18 |
| Penalties | 20 |
| Total | 424 |

The console output exactly matched all nine expected application lines. Windows Swing smoke testing exercised sign-in, minimum layout, search, navigation, recommended-book selection, rated return with late-fee estimate, saving, dark theme, sample catalog and batch borrow picker. Captures were taken from the running interface with fictional test records. The original V1.0 build additionally passed its 110 checks, and V1.1 and V1.2 compiled independently with their console fixture matched. The earlier version-specific expanded test suites were not rerun separately during this portfolio verification.

## Engineering challenges and limitations

Maintaining the original academic model while adding richer behavior required retaining its public methods and fixed-size storage while coordinating loan records elsewhere. The persistent representation must restore identities and referential relationships, including older schemas. Separation of domain and UI operations made it possible to add a desktop workflow while preserving the console entry point. CSV escaping, input size limits, salted password derivation, cover decoding and atomic replacement address specific local file and input concerns.

LIBRIX is a local, single-writer application. It does not synchronize between users or run an application server. XML records are not encrypted. The account, theme and covers have independent lifecycles and do not share a transactional backup with the catalog. Replacing an XML path can detach the cover namespace. Atomic replacement support is required by the save process. The recommendation method is a deterministic score based on recorded history and existing catalog metadata. It does not establish predictive recommendation accuracy. Cross-platform desktop or executable compatibility beyond the tested Windows environment has not been verified.

## Future development

Potential future work includes signed Windows launcher distribution, additional platform build validation, improved migration of cover namespaces and independent accessibility evaluation. A transactional storage backend would be needed for robust concurrent access. Any future implementation should preserve the original V1.0 demonstration and the verified behavior of the current domain service. The reservation waiting list was removed from the V1.3 scope.

## Conclusion

LIBRIX demonstrates an incremental engineering approach: a Java academic foundation, persistent domain state, coordinated transaction rules, a full local desktop interface and derived lending insight. The preserved development snapshots establish the progression of the system, and the regression and GUI checks show verified behavior of the current source. The final version provides a working local library-management experience with documented limits and independent build instructions.

## References and implementation evidence

- LIBRIX V1.0–V1.3 source snapshots and accompanying Java regression tests, including the original `Demo` fixture.
- Original CSC310L LIBRIX project report, preserved separately as a private academic record.
- Original development and verification records for V1.1–V1.3; the technical content was cross-checked against current source, and private academic metadata has been omitted from this report.
- Portfolio revalidation of the copied source and portable archive, including JDK compiler output, standalone checks, screenshot artifacts and class-file SHA-256 comparison.
