# Danousy AI — Personal Finance & Budgeting (Java 17 + JavaFX)

A Java OOP university project meeting Project 4: AI-Assisted Personal Finance and Budgeting.
Manage manually entered accounts and transactions, **set your OWN monthly budgets per category**, monitor spending,
detect unusual spending with configurable strategies, track savings goals, and request AI-assisted recommendations.
No real bank integration, external data sources, or financial account credentials are required.

## Quick start on Windows (PowerShell)

Requirements: JDK 17+ and Apache Maven installed (run `java -version` and `mvn -version`).

1. Extract the ZIP to `C:\Projects\Danousy_AI_Final` (avoid OneDrive-synced folders if Maven fails to create target directories).
2. In the folder containing `pom.xml`, run:

```powershell
mvn clean test
mvn javafx:run
```

**Without an API key the app still runs**, using explicitly marked offline advice and keyword categorization.

## Gemini API (preferred for your university demonstration)

Create your own API key at https://aistudio.google.com/apikey . In the **same PowerShell window** as Maven:

```powershell
$env:AI_PROVIDER="gemini"
$env:GEMINI_API_KEY="PASTE_YOUR_OWN_KEY_HERE"
$env:GEMINI_MODEL="gemini-3.5-flash-lite"
mvn javafx:run
```

**Do not commit or share keys.** A detected key does not prove a successful API call. If a call fails or is rate-limited,
the UI keeps working and AI explanations are marked `[Offline fallback]`. The available free-tier limits depend on Google's account and model policy.

## OpenAI API (optional)

```powershell
$env:AI_PROVIDER="openai"
$env:OPENAI_API_KEY="PASTE_YOUR_OWN_KEY_HERE"
$env:OPENAI_MODEL="gpt-4o-mini"
mvn javafx:run
```

Your ChatGPT subscription does **not** automatically supply API credits. Use `$env:AI_PROVIDER="offline"` for a no-key demo.
If `AI_PROVIDER` is unset, the app prefers Gemini if `GEMINI_API_KEY` is present, then OpenAI if `OPENAI_API_KEY` is present, otherwise offline.

## UI guide — user-controlled budgets

1. Start on **Overview**. There are **no preset category spending limits**. The **Accounts** page lets you add accounts with an opening balance.
2. Click **+ Set budget**. Choose a category, a date within the **month**, and your own positive amount in TND. Save.
3. Repeat to add different categories or months. Click **Edit** to change a limit, or **Remove** to delete one.
4. Use the **‹ / ›** arrows in the top bar to switch the displayed month. Budget usage and alerts apply only to that month.
5. Click **Alert rules** to choose `Budget threshold` (warning % is configurable, default 80%) or `Category average` (multiplier configurable, default 1.5).
6. Open **Transactions**, enter income/expenses, choose a category **and which account to use**. **Suggest category with AI** can propose a category, but you always review it before saving.
7. Open **Savings goals**. Create a goal and use **+ Add savings** to record progress. Click **Generate savings advice** for rule-based suggestions plus AI commentary that considers detected alerts.

All money amounts are `BigDecimal`. Monthly **income minus expenses is net cash flow**; it is not the actual account balance or cash automatically moved to savings.
Budget limits, transactions, and goals are currently **in-memory during the running session**; restart resets them. This is suitable for the assignment's sample/manual-entry requirement, but persistence is not implemented.

## Goal deadlines, financial realism, and night mode (updated)

1. On **Savings goals**, choose **+ Add a savings goal**. A **future deadline is required**; no default six months is invented. The app shows the date on the goal card.
2. Use **Extend deadline** on a goal. The new date must be later than the existing date; subsequent advice recalculates the monthly payment from `(target - saved) / monthly periods remaining` using `BigDecimal` (rounding UP to two decimals).
3. Use **Safety reserve** on the Savings goals screen to enter money earmarked for rent, bills, emergencies or other commitments. The estimated monthly surplus is `max(0, recorded income - recorded expenses - safety reserve)`, NOT confirmed cash available to transfer. Start with a realistic nonzero reserve.
4. Choose the specific goal in the advice selector. AI explanations receive the Java-calculated plan, the deadline and anomaly alerts. The model is told **not** to invent balances or advise immediately transferring the whole net amount.
5. Click **☾ Night mode** in the top toolbar to toggle dark/light themes without losing your current session data.
6. In the **+ Add savings** dialog, enter an amount already saved toward the goal; this updates goal progress, but does **not** transfer funds between accounts. Record any associated bank movement separately as a transaction.

**How monthly periods are counted:** Danousy uses the number of calendar-month transitions between today and the deadline (minimum one future contribution period). For a deadline in the current month or next month, a one-period estimate is shown. The actual number of days left is also displayed in the advice. If the goal is overdue, advice asks you to extend the deadline. This is a planning estimate, not a payment schedule or a promise of affordability.

**No real-world financial guarantees:** The system may not know about future bills, debts, taxes, competing goals, partial months or actual account liquidity. Update the reserve accordingly; never interpret an estimated surplus as verified disposable income.

## Required demonstration scenarios

```powershell
# Console demonstration, no API key required:
mvn -q exec:java -Dexec.mainClass=Main -Dexec.args="--demo"
```

Note: `exec:java` may require the Maven Exec Plugin to be downloaded, and JavaFX classes on its classpath.
The reliable supported run command is `mvn javafx:run`; the console scenarios are implemented in `Main.main("--demo")`.

- **Scenario 1:** Set monthly Dining budget 200 TND, spend 260 TND, receive HIGH alert (60 TND over).
- **Scenario 2:** Compare `ThresholdAnalysis` with `AverageSpendingAnalysis` on the same transactions.
- **Scenario 3:** Savings goal, overspending alert passed to `SavingsAdvisor`, and tailored advice.
- **Scenario 4:** Compare keyword, manual, and AI+fallback categorization.

## Testing

```powershell
mvn test
```

Tests include exact totals, budget usage and editing, month separation, category selection, configurable anomalies, dated goals, deadline extensions, missing deadlines, safety reserve and projected shortfalls, mock Gemini/OpenAI HTTP responses, and fallback on API failures. No real keys are needed for tests.

You can also run the 33 dependency-free domain/API checks with only a JDK by compiling all Java classes except `FinanceDashboard.java` and `Main.java`, plus `ProjectRequirementsCheck.java`.

## Code structure and design

- `User`, `Account`, `Transaction`, `Category` — data and ledger
- `Budget`, `FinancialGoal`, `SpendingSummary`, `SavingsPlan` — exact calculations, editable deadlines and savings projections
- `FinanceManager`, `SpendingAnalyzer`, `SavingsAdvisor` — separate responsibilities
- `CategorizationStrategy` with manual, keyword, and AI implementations
- `AnalysisStrategy` with configurable budget thresholds and average-category analysis
- `AIService` with `GeminiService`, `OpenAIService`, `FallbackAIService` — **polymorphism**
- `FinanceDashboard extends Application` — JavaFX UI with inheritance, dark-mode toggle, goal deadline editing, and network calls on a background `Task`
## Privacy and limitations

- Use fictional/example transactions for tests and demos; no banking APIs are connected.
- The model sees only the financial summary, goal, alerts, or a description supplied to it.
- Do not send genuine account numbers, personal financial details, keys, or bank credentials to any provider.
- Model advice is informational, can be wrong, and does not drive monetary calculations.
- A real end-to-end Gemini/OpenAI call requires your own account, quota and internet connection.
- JavaFX startup and network access must be validated on your Windows PC; only domain and mocked-HTTP paths have been verified in this deliverable environment.
