# LIBRIX

LIBRIX is a local Java desktop application for managing a library's collection, members and lending history. It emerged from a CSC310/CSC310L object-oriented programming project and expanded from a seven-class console application into a Swing workspace with XML persistence, policy-based lending and interactive reporting.

**Current source version:** V1.3 (implemented and tested) · **Java:** JDK 25 · **Desktop:** Java Swing · **Storage:** XML · **Distribution:** Windows executable (requires JDK 25+)

![LIBRIX V1.3 catalog with a fictional sample collection](assets/screenshots/sample-catalog.png)

## Implemented features

- Maintain book and magazine records, including categories and locally imported covers, and find entries by title, author, category or ID.
- Add and edit members, track their current loans, and protect items and members with active loans from deletion.
- Borrow up to three items concurrently per member using validated batch operations, return through the recorded borrower, and track persistent transaction histories.
- View due dates, overdue records, past loans and estimated or final late fees. Change the borrowing period for future loans.
- Rank up to six available books from a member's borrowing history and catalog popularity. Review optional one-to-five-star book ratings and catalog averages.
- Monitor current library totals and seven days of lending activity. Export catalog and loan reports in UTF-8 CSV.
- Use a locally hashed librarian password, light/dark themes and explicit XML save, backup and reload controls.

The program uses the JDK's Swing and AWT classes with custom component styling. A local account gates the interface. Library XML remains readable on disk.

## Interface

| Dashboard | Return confirmation |
| --- | --- |
| ![Dashboard with counts for an isolated test library](assets/screenshots/dashboard-minimum.png) | ![Optional book rating and estimated overdue fee](assets/screenshots/return-rating.png) |
| [Member management](assets/screenshots/members-smoke.png) | [Recommendations](assets/screenshots/recommendations-smoke.png) |
| [Three-item borrow picker](assets/screenshots/borrow-picker-dark.png) | [Loan history](assets/screenshots/returned-loan-row.png) |

Screenshots are direct captures of the running V1.3 Swing application during its automated Windows smoke test. The data is fictional or created for testing.

## Download for Windows

[Download LIBRIX v1.3.0](https://github.com/Hasan-ysn/LIBRIX/releases/tag/v1.3.0). Install JDK 25 or newer, extract `LIBRIX-1.3-Windows-JDK25.zip`, and open `LIBRIX.exe`. Set `JAVA_HOME` to the JDK installation or add its `bin` directory to `PATH`. The lightweight ZIP requires an installed Java runtime. The launcher is unsigned.

## Run from source

Install JDK 25, ensure `JAVA_HOME` refers to that JDK, and open PowerShell in the repository root.

```powershell
.\run.ps1
```

The script compiles the source and opens Swing. An optional `-DataDirectory` parameter selects a separate local data folder, for example:

```powershell
.\run.ps1 -DataDirectory .\data-demo
```

Create a librarian account at first launch. A new workspace is seeded with a sample collection to demonstrate the interface. Open **Settings** to manage the active XML file, open the sample library or update lending preferences. Save catalog and loan changes explicitly before quitting.

For manual compilation, testing and the console demo, see the [build and verification guide](docs/build-and-test.md). The published lightweight Windows executable was launch-tested on Windows 11 with JDK 25, and its public download matches the original verified package. The historical runtime-bundled archive was also launch-tested. See [Windows packaging](packaging/windows/README.md) for reproducible launcher and JAR build instructions.

## Engineering design

```mermaid
flowchart LR
    UI["Swing UI\nLibrixApp / dialogs"] --> L["Library domain service"]
    L --> M["Member / LibraryItem arrays"]
    L --> H["Loan history / due dates / fees"]
    L --> R["Book recommendation and rating logic"]
    L <--> S["XML storage\nvalidated LibrarySnapshot"]
    S <--> X["Local XML and backup"]
    UI --> F["DesktopFiles"]
    F --> Y["Account, covers, theme and CSV files"]
```

The console and desktop entry points share the Java domain model. The application coordinates state changes through `Library`, validates imported XML into a detached snapshot, and separates the catalog file from local user preferences and credentials. See [architecture](docs/architecture.md) and the [technical report](docs/technical-report.md) for design details.

## Development milestones

| Version | Implemented milestone | Source |
| --- | --- | --- |
| V1.0 | Original academic console implementation: classes, interface, fixed-capacity arrays and borrow/return demo | [Snapshot](versions/V1.0/) |
| V1.1 | XML, stable identity restoration, loan ownership, timestamps, deadlines, history and guarded maintenance | [Snapshot](versions/V1.1/) |
| V1.2 | Swing GUI, sign-in, search, categories, covers, sample catalog, CSV reports and themes | [Snapshot](versions/V1.2/) |
| V1.3 | Dashboard, batch borrowing, recommendations, optional ratings and late fees | Current root |

Historical snapshots preserve their own source and tests. Build each version independently, since they share Java package and class names.

## Verification and limitations

A clean JDK 25.0.2 compilation of V1.3 passed 424 automated checks, the exact nine-line console demonstration, and the Swing workflow smoke test. V1.0, V1.1 and V1.2 also compiled and reproduced their console fixture. V1.0 passed all 110 original standalone checks.

LIBRIX is a single-workspace, local application. XML records remain unencrypted. The password gate is intended for local GUI access. Covers have an independent directory lifecycle and are associated with an XML file path. Saving requires atomic file replacement support. Concurrent multi-user operations, online synchronization and payment collection are outside this version. The recommendation logic uses deterministic history and popularity scoring. The reservation feature was removed from the V1.3 scope.

## Documentation

- [Architecture](docs/architecture.md)
- [Build and verification](docs/build-and-test.md)
- [Technical report (PDF)](docs/technical-report.pdf) · [Markdown edition](docs/technical-report.md)
- [Interface walkthrough](docs/user-guide.md)
- [Version history](CHANGELOG.md)

Developed by **Hasan Yassin**, Computer Engineering student, as a Java academic project with extended engineering features. Development was AI-assisted under instructor-approved coursework arrangements.

## License

Project-owned source code is available under the [MIT License](LICENSE). Third-party components and dependencies retain their respective licenses.
