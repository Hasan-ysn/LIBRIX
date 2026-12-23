# System architecture

## Model and boundaries

```mermaid
classDiagram
    class Transaction {
        <<interface>>
        +borrowItem(int itemID)
        +returnItem(int itemID)
    }
    class LibraryItem {
        -itemID
        -title
        -available
    }
    class Book {
        -author
        -category
    }
    class Magazine {
        -issueDate
    }
    class Member {
        -memberID
        -firstName
        -lastName
    }
    class Library
    class Loan
    class LibrarySnapshot
    class XmlLibraryStorage
    class LibrixApp
    class DesktopFiles
    Transaction <|.. LibraryItem
    LibraryItem <|-- Book
    LibraryItem <|-- Magazine
    Library o-- LibraryItem
    Library o-- Member
    Library o-- Loan
    Library ..> LibrarySnapshot
    XmlLibraryStorage ..> LibrarySnapshot
    LibrixApp --> Library
    LibrixApp --> DesktopFiles
    LibrixApp --> XmlLibraryStorage
```

The original V1.0 architecture uses seven Java types. `Transaction` defines the item borrow/return contract. A concrete `LibraryItem` implements validation and shared state, and `Book` and `Magazine` extend it with publication-specific data and polymorphic descriptions. `Library` holds fixed-capacity private arrays and scans the occupied entries for IDs. The `Demo` scenario exercises registered members and items, one borrow, one return and catalog printing.

V1.1 extends the same model with immutable `Loan` records, stable identity restoration via `LibrarySnapshot`, and borrower ownership. A managed `LibraryItem` delegates state changes to its owning library. Borrow and return coordinate both availability and the active/completed loan state. A completed loan retains identifying snapshots after catalog and member edits or deletions. Deletion is blocked while an active loan references the item or member.

V1.2/V1.3 use `library.ui.LibrixApp` to render dashboards and screens. `DesktopFiles` handles settings, account, covers and export files. Swing UI code dispatches disk operations with `SwingWorker` and refreshes views after domain mutations. `PremiumStyle` supplies the custom light and dark treatment.

## Borrowing sequence

```mermaid
sequenceDiagram
    actor Librarian
    participant UI as Swing loan dialog
    participant L as Library
    participant I as LibraryItem
    participant H as Loan records
    Librarian->>UI: Select borrower and available items
    UI->>L: Validate batch and borrow
    L->>L: Check registered member, capacity, IDs and 3-loan limit
    L->>I: Mark each item borrowed
    L->>H: Create dated loans
    alt A transition fails
        L->>I: Roll back previous item state changes
        L->>H: Restore previous transaction state
        L-->>UI: Rejected operation
    else All transitions succeed
        L-->>UI: Successful operation, refresh displays
    end
```

Borrowed and return timestamps use the domain clock. A new loan records the selected period and Beirut local calendar due date. Returning verifies the active loan and the original borrower. Completed records retain their actual return time, and completed book loans may carry a one-to-five-star rating.

## Storage flow

`XmlLibraryStorage` serializes and restores the `LibrarySnapshot`. The parser limits XML size to 5 MiB, rejects unsupported layouts and disables external entities and DTDs. Validation is completed before domain state restoration. The current schema is 6, with backward-compatible loading for schemas 1–5. Legacy unknown due dates and unrated loans are retained as unknown/unrated. New saves upgrade the representation and preserve valid prior XML bytes through the separate backup operation.

File export and storage use temporary sibling files and atomic replacement when supported by the filesystem. A failed move surfaces an error. XML and the backup are separate files, rather than a cross-file transaction. Libraries are single-process/single-writer workspaces.

`DesktopFiles` creates the local librarian account with PBKDF2-HMAC-SHA256 (600,000 rounds, 16-byte random salt, 256-bit hash). The password is verified using constant-time hash comparison. The account gates Swing access, and direct access to the XML remains subject to local filesystem permissions. Themes and cover images persist in separate local files. Cover namespace hashes use the normalized XML path and item ID. Cover imports enforce size and pixel limits and scale images to at most 1200 × 1200 pixels. CSV export quotes fields and neutralizes potentially executable formula-like text.

## Recommendations and fees

`BookRecommendations` builds the history-based counts of borrowers and the popularity counts of each item. It filters out unavailable, previously borrowed and non-book candidates. The score is `2 × category count + author count`. Candidates are ordered by score, popularity, normalized title and ID, returning at most six suggestions. `LatePenalty` derives a fee from late calendar days in the loan's deadline zone, at 10,000 LBP per day and capped at 100,000 LBP. Active loans use the assessment date, while completed loans use the recorded return date. The date due itself is fee-free.
