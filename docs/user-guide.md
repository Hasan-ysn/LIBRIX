# Desktop user guide

LIBRIX works with a local catalog and borrower records. First launch creates an account for the local librarian. The password must be eight to 256 characters. The data folder stores the account and local preferences separately from the XML catalog.

## Main workflows

1. **Dashboard:** Review total and available catalog items, members, active loans and overdue records. The chart shows borrowing events across the most recent seven dates in Beirut.
2. **Catalog:** Search and select an item card to see its details. Use **Add item** to create a book or magazine. Books can have a category and optional local cover image. Edit records or delete them when the current lending state permits it.
3. **Members:** Add, search or edit members, inspect current loans and open book recommendations. Members with active loans cannot be deleted.
4. **Loans:** Choose a borrower and available items. An existing active loan counts toward the three-item maximum. Use the list filter for all, active, overdue or completed loans and select a row to return. The return confirmation may record a rating and shows the late-fee estimate when applicable.
5. **Reports:** Export the visible library or loan report as a CSV file. Choose a destination outside version control for real records.
6. **Settings:** Switch the theme, change the borrowing period for future transactions, choose or save the active library file, open an available backup or load the independent sample collection.

![Settings showing the lending-period selector and file controls](../assets/screenshots/settings-slider.png)

## Backups and local data

Use **Save** after catalog or loan changes. The interface warns about unsaved data when changing or closing a library. A previous valid library file can be retained in its `.bak` file. Cover files, themes and the local librarian account are separate from the library XML, so back up the data directory as well as the catalog. If an XML file moves to a new path, the corresponding covers may need to be attached again. Keep private accounts, library files, cover folders and reports outside the repository.

## Historical console version

For the original academic implementation, build the `versions/V1.0/` folder independently and run `library.Demo`. The example constructs a two-member library, adds a book and magazine, borrows and returns the book, and prints the final catalog. Its operations illustrate the original item-availability model before extended loan ownership and persistence were introduced.
