# UC-003: Browse Books

## 1. Overview

| Field | Description |
|---|---|
| Use Case ID | UC-003 |
| Use Case Name | Browse Books |
| Primary Actor | User |
| Goal | Allow users to discover books through browsing, searching, filtering, and AI-powered recommendations. |
| Priority | High |

## 2. Preconditions

- The user has successfully logged in.
- The user is on the Home Page.
- The book collection is available in the database.

## 3. Trigger

The user opens the Home Page or interacts with the book browsing features.

## 4. Main Flow

1. The system displays the available books on the Home Page.
2. By default, AI Recommendations are enabled.
3. The system retrieves the user's preferred genres, English level, and reading history.
4. The AI recommendation model evaluates the available books based on these factors and sorts them according to their recommendation relevance.
5. The user can scroll through the displayed book collection.
6. The user can perform the following actions:
    - **Search:** Enter a book title or author name to find matching books.
    - **Filter:** Select one genre and/or one English level to narrow down the displayed books.
    - **Toggle AI Recommendations:** Enable or disable AI-powered sorting.
7. When AI Recommendations are disabled, the system sorts the displayed books alphabetically by title.
8. When the user selects a book, the system redirects them directly to the Reading Page.

## 5. Alternative Flows

- **Disable AI Recommendations:** The user turns off the recommendation toggle, and the system switches to alphabetical sorting by book title.
- **Enable AI Recommendations:** The user turns on the recommendation toggle, and the system sorts books according to AI-recommended relevance.
- **Search Books:** The user enters a search query, and the system displays books whose titles or author names match the query.
- **Filter Books:** The user selects a genre, an English level, or both. The system displays books matching the selected criteria.
- **Combine Search and Filters:** The user can search for books while applying genre and/or English level filters simultaneously.
- **No Matching Books:** If no books match the search query or selected filters, the system displays an appropriate message.

## 6. Postconditions

### Successful Book Selection
- The selected book is opened on the Reading Page.

### Browsing Without Selection
- The user remains on the Home Page.
- The current search query, selected filters, and sorting mode remain applied while browsing.

## 7. Acceptance Criteria

### AC-1: Display Available Books

Given the user opens the Home Page,
When the system retrieves the book collection,
Then the system displays the available books
And enables AI Recommendations by default.

### AC-2: Display AI-Powered Recommendations

Given AI Recommendations are enabled,
When the system retrieves the user's preferred genres, English level, and reading history,
Then the AI recommendation model evaluates the available books using these factors
And sorts the books according to their recommendation relevance.

### AC-3: Disable AI Recommendations

Given AI Recommendations are enabled,
When the user disables the recommendation toggle,
Then the system sorts the displayed books alphabetically by title.

### AC-4: Enable AI Recommendations

Given AI Recommendations are disabled,
When the user enables the recommendation toggle,
Then the system sorts the displayed books according to AI-recommended relevance.

### AC-5: Search Books

Given the user enters a search query,
When the system processes the query,
Then the system displays books whose titles or author names match the query
And displays an appropriate message if no matching books are found.

### AC-6: Filter Books

Given the user selects a genre, an English level, or both,
When the system applies the selected filters,
Then the system displays only books matching the selected criteria
And displays an appropriate message if no books match.

### AC-7: Combine Search and Filters

Given the user has entered a search query and selected one or more filters,
When the system processes the search and filter criteria,
Then the system displays only books matching the search query and all selected filters
And displays an appropriate message if no books match.

### AC-8: Open Selected Book

Given the user is browsing the available books,
When the user selects a book,
Then the system opens the selected book on the Reading Page if the user has access to it
And displays the purchase confirmation dialog if the selected book is locked.