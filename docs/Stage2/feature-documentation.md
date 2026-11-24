# Feature Documentation

This guide maps the Stage 1 requirements to the current implementation. The
requirements below are summaries; see the linked Stage 1 sections for their
full wording. The current Stage 2 report includes screenshots for F01-F12 and
the CLI on pages 24-26. The notes below identify screenshots that should be
replaced or supplemented because they do not clearly show a completed action.

If you add separate image files, save them under `docs/Stage2/screenshots/` and
use sample account data. Hide API keys, passwords, verification codes, and
real financial details before capturing. For example:

```markdown
![F01 account creation form](screenshots/F01-account-creation.png)
```

## F01 — Account Creation

- **Original requirement:** Let a user register with an email, phone number,
  password, and contact preference; validate the inputs and save a new account.
  See [Stage 1 F01](../Stage1/EECS3311_Course_Project_Stage_1.md#f01---account-creation).
- **Implementation:** `LoginGUI` collects the details, `AccountController`
  validates and creates a `User`, `PasswordHasher` hashes the password, and
  `DatabaseService` persists the account.
- **Difference:** No material difference is identified in the Stage 2 report.
- **Screenshot evidence:** Stage 2 report, p. 24. It shows the login screen;
  replace or supplement it with the create-account tab and a successful
  registration result.

## F02 — Dashboard Balance

- **Original requirement:** Allow the user to enter and display account balance
  information, with invalid input reported to the user. See
  [Stage 1 F02](../Stage1/EECS3311_Course_Project_Stage_1.md#f02---dashboard-receiving-information).
- **Implementation:** `DashBoardGUI` displays balances and delegates updates to
  `DashboardController`; balance data is stored by `DatabaseService`.
- **Difference:** No material difference is identified in the Stage 2 report.
- **Screenshot evidence:** Stage 2 report, p. 24. The dashboard screenshot
  shows a zero balance; add a screenshot with a nonzero saved balance.

## F03 — Dashboard Categories

- **Original requirement:** Let the user create named balance categories and
  display their balances on the dashboard. See
  [Stage 1 F03](../Stage1/EECS3311_Course_Project_Stage_1.md#f03---categories-for-dashboard).
- **Implementation:** `DashboardController` manages `Category` data and
  `DashBoardGUI` displays the categories; `DatabaseService` persists them.
- **Difference:** The `CategoryGroup` composite is implemented, but the
  production GUI displays a flat category list rather than nested groups
  (Stage 2 report, known limitation L2).
- **Screenshot evidence:** Stage 2 report, p. 24. The dashboard shows multiple
  categories and balances.

## F04 — Monthly Expenses

- **Original requirement:** Record expenses, assign them to categories, and
  show monthly totals; use AI to suggest a category with manual selection as a
  fallback. See
  [Stage 1 F04](../Stage1/EECS3311_Course_Project_Stage_1.md#f04---monthly-expense).
- **Implementation:** `ExpenseGUI` and `ExpenseController` record expenses,
  assign categories, and retrieve monthly totals. The categorization adapter
  provides suggestions; the user can choose a category.
- **Difference:** Expenses are entered in the application; automatic import of
  new transactions is not implemented. This is consistent with the Stage 1
  implementation note describing manual entry and category selection.
- **Screenshot evidence:** Stage 2 report, pp. 24-25. Add or replace with a
  completed expense showing its assigned category and updated monthly total.

## F05 — Savings Goal Tracker

- **Original requirement:** Create a savings goal with a target and timeframe,
  then display progress. See
  [Stage 1 F05](../Stage1/EECS3311_Course_Project_Stage_1.md#f05---save-goal-tracker).
- **Implementation:** `SavingsGoalGUI` uses `SavingsController` and
  `SavingsGoalBuilder` to create goals, record contributions, and display
  progress.
- **Difference:** Progress is updated through recorded contributions; the Stage
  2 materials do not describe automatic synchronization with an account
  balance.
- **Screenshot evidence:** Stage 2 report, p. 25. The goal-entry screenshot is
  empty; add a created goal showing its target and progress.

## F06 — AI Chatbox

- **Original requirement:** Let the user submit a financial question to an AI
  and display its response. See
  [Stage 1 F06](../Stage1/EECS3311_Course_Project_Stage_1.md#f06---ai-chatbox).
- **Implementation:** `ChatGUI` calls `AIController`, which uses the finance
  agent and financial-data facade to answer questions. Conversation memory
  and financial-data tools support grounded responses. The CLI also offers
  interactive assistant chat.
- **Difference:** No material difference is identified in the Stage 2 report.
- **Screenshot evidence:** Stage 2 report, p. 25. It shows a question and
  response in the chat window.

## F07 — AI Budget Recommendation

- **Original requirement:** Analyze the user's finances and recommend weekly
  or monthly category budgets. See
  [Stage 1 F07](../Stage1/EECS3311_Course_Project_Stage_1.md#f07---ai-powered-suggested-monthly-andor-weekly-budget).
- **Implementation:** `BudgetGUI` and `BudgetController` request a recommendation;
  `BudgetAI` uses financial data and a historical-spending baseline to produce
  suggested category amounts.
- **Difference:** Income is not tracked. The Stage 2 report notes that budget
  baselines use historical expense averages instead of user-reported income
  (known limitation L3).
- **Screenshot evidence:** Stage 2 report, p. 25. It shows a generated budget
  recommendation.

## F08 — Savings Recommendation

- **Original requirement:** Recommend how much to save toward a selected goal
  and provide advice based on the user's financial information. See
  [Stage 1 F08](../Stage1/EECS3311_Course_Project_Stage_1.md#f08---make-recommendations-based-on-savings-goal-ex-save-this-much).
- **Implementation:** `SavingsController` obtains financial context and calls
  `SavingsAI`; the agent calculates a monthly target and generates advice.
- **Difference:** No additional difference is identified in the Stage 2 report.
- **Screenshot evidence:** Stage 2 report, p. 25. It shows a savings
  recommendation.

## F09 — Budget vs. Actual Spending

- **Original requirement:** Compare a saved budget with recorded expenses for
  a selected period and show variances by category and in total. See
  [Stage 1 F09](../Stage1/EECS3311_Course_Project_Stage_1.md#f09---budget-vs-actual-spent).
- **Implementation:** `BudgetController.compareBudgetToActual` obtains the
  budget and expense totals, then `BudgetComparison` computes variances for
  `BudgetGUI` to display. Weekly periods start on Monday; monthly periods use
  the calendar month.
- **Difference:** The comparison workflow was completed after the original
  design; the Stage 2 report describes this implementation change in section
  C3. The original asks for a percentage variance, but the GUI currently shows
  a monetary variance (Stage 2 report, p. 14). The report now explains that
  percentage calculation and display were omitted during implementation;
  implementing them is still needed to fully meet the original requirement.
- **Screenshot evidence:** Stage 2 report, p. 25. It shows budget, actual
  spending, and monetary variance.

## F10 — Two-Factor Authentication

- **Original requirement:** After password verification, send a one-time code
  to the user's chosen contact method and require it to finish login. See
  [Stage 1 F10](../Stage1/EECS3311_Course_Project_Stage_1.md#f10---2fa).
- **Implementation:** `AccountController` verifies credentials and requests a
  code through `TwoFactorAuthenticationProxy`; codes expire, are single-use,
  and repeated failures trigger a lockout.
- **Difference:** Codes are printed to the application console rather than
  sent by email or SMS. This development-only choice avoids an external
  delivery service and is documented in the Stage 2 report.
- **Screenshot evidence:** Stage 2 report, p. 26. The captured verification
  code is visible; redact it or replace it with a fresh sample before sharing.

## F11 — Recurring Expenses

- **Original requirement:** Create, pause/resume, and delete scheduled expenses,
  recording due expenses without duplicates. See
  [Stage 1 F11](../Stage1/EECS3311_Course_Project_Stage_1.md#f11---manage-recurring-expenses).
- **Implementation:** `RecurringExpensesGUI` and
  `RecurringExpenseController` manage schedules. Due occurrences are caught
  up without duplicates, and month-end dates are preserved.
- **Difference:** F11 was added after the initial F01–F10 design; its addition
  and rationale are described in the Stage 2 report, section C1.
- **Screenshot evidence:** Stage 2 report, p. 26. It shows recurring schedules
  and their active/paused states.

## F12 — Spending Trends

- **Original requirement:** Summarize expenses over a date range by category
  and compare with the preceding period when possible. See
  [Stage 1 F12](../Stage1/EECS3311_Course_Project_Stage_1.md#f12---view-spending-trends).
- **Implementation:** `SpendingTrendsGUI` requests aggregates from
  `SpendingTrendsController` and displays category totals and period trends.
- **Difference:** F12 was added after the initial F01–F10 design; its addition
  and rationale are described in the Stage 2 report, section C1.
- **Screenshot evidence:** Stage 2 report, p. 26. It shows category totals for
  the selected period.

## Command-Line Interface

- **Original requirement:** The CLI was initially intended to provide access
  to the application's main features. See the Stage 2 report, section C2.
- **Implementation:** The executable JAR supports GUI launch, help, account
  create/login/verify/status, interactive assistant chat, and a one-question
  assistant mode that reads a UTF-8 task file. See the CLI section in the
  [README](../../README.md).
- **Difference:** The CLI does not expose every financial feature; expenses,
  goals, budgets, recurring expenses, and trends remain available through the
  GUI. Task-file mode requires an existing account and the configured AI
  service. The report's C2 section on p. 13 now describes the current CLI
  commands and standalone JAR.
- **Screenshot evidence:** Stage 2 report, p. 26, shows interactive assistant
  chat. Add a terminal capture of the standalone JAR's `assistant ask --input`
  command and its response to document the new task-file mode.
