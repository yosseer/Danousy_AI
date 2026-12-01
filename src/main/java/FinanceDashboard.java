import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

/** JavaFX dashboard for tracking transactions, budgets, alerts, and savings goals. */
public final class FinanceDashboard extends Application {
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy");
    private static final List<Category> CATEGORIES = List.of(
            new Category(1, "Dining"),
            new Category(2, "Groceries"),
            new Category(3, "Transport"),
            new Category(4, "Entertainment"),
            new Category(5, "Other"));
    // Budgets intentionally start EMPTY: each user chooses their own limits.
    private YearMonth period = YearMonth.now();
    private BigDecimal warningPercent = new BigDecimal("80");
    private BigDecimal averageMultiplier = new BigDecimal("1.5");
    private String analysisMode = "Budget threshold";
    private Label monthLabel;
    private final User user = new User(1, "You", "you@example.com");
    private final Account account = new Account(1, "Main account", BigDecimal.ZERO);
    private final AIService aiService;
    private final CategorizationStrategy aiCategorization;
    private final SpendingAnalyzer analyzer;
    private final SavingsAdvisor advisor;
    private final FinanceManager manager;
    private final Map<Page, Button> navigationButtons = new EnumMap<>(Page.class);

    private Stage stage;
    private String stylesheet;
    private StackPane pageHost;
    private Label pageTitle;
    private Label pageSubtitle;
    private Page currentPage = Page.OVERVIEW;
    private boolean darkMode = false;
    private Scene currentScene;
    private Button themeButton;


    public FinanceDashboard() {
        user.addAccount(account);
        AIService ai = AIServiceFactory.create();
        aiService = ai;
        aiCategorization = new AICategorization(ai, CATEGORIES, keywordFallback());
        analyzer = new SpendingAnalyzer(user, period,
                new ThresholdAnalysis(user::getBudgets, warningPercent), ai);
        advisor = new SavingsAdvisor(ai);
        manager = new FinanceManager(user, account, analyzer, advisor, new ManualCategorization());
    }

    private static CategorizationStrategy keywordFallback() {
        Map<String, Category> keywords = new LinkedHashMap<>();
        keywords.put("restaurant", CATEGORIES.get(0));
        keywords.put("pizza", CATEGORIES.get(0));
        keywords.put("cafe", CATEGORIES.get(0));
        keywords.put("coffee", CATEGORIES.get(0));
        keywords.put("carrefour", CATEGORIES.get(1));
        keywords.put("grocery", CATEGORIES.get(1));
        keywords.put("market", CATEGORIES.get(1));
        keywords.put("taxi", CATEGORIES.get(2));
        keywords.put("bolt", CATEGORIES.get(2));
        keywords.put("bus", CATEGORIES.get(2));
        keywords.put("cinema", CATEGORIES.get(3));
        keywords.put("concert", CATEGORIES.get(3));
        return new KeywordCategorization(keywords, CATEGORIES.get(4));
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        var stylesheetUrl = Objects.requireNonNull(getClass().getResource("/danousy.css"),
                "Missing JavaFX stylesheet: danousy.css");
        stylesheet = stylesheetUrl.toExternalForm();

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-shell");
        root.setLeft(createSidebar());

        VBox workspace = new VBox(0);
        workspace.getStyleClass().add("workspace");
        workspace.getChildren().addAll(createTopBar(), createPageArea());
        VBox.setVgrow(workspace.getChildren().get(1), Priority.ALWAYS);
        root.setCenter(workspace);

        Scene scene = new Scene(root, 1320, 860);
        currentScene = scene;
        scene.getStylesheets().add(stylesheet);
        stage.setTitle("Danousy | Personal finance");
        stage.setMinWidth(1050);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.show();
        navigateTo(Page.OVERVIEW, false);
    }

    private VBox createSidebar() {
        VBox sidebar = new VBox(24);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(238);
        sidebar.setMinWidth(220);

        var logoUrl = Objects.requireNonNull(getClass().getResource("/danousy-wordmark.png"),
                "Missing Danousy logo: danousy-wordmark.png");
        Image logoImage = new Image(logoUrl.toExternalForm());
        if (logoImage.isError()) {
            throw new IllegalStateException("Unable to load the Danousy logo", logoImage.getException());
        }
        ImageView logo = new ImageView(logoImage);
        logo.setFitWidth(174);
        logo.setFitHeight(48);
        logo.setPreserveRatio(true);
        StackPane logoPlate = new StackPane(logo);
        logoPlate.getStyleClass().add("logo-plate");
        logoPlate.setAlignment(Pos.CENTER_LEFT);

        Label tagline = new Label("MONEY, MADE CLEAR.");
        tagline.getStyleClass().add("sidebar-tagline");
        VBox brand = new VBox(5, logoPlate, tagline);

        Label navigationLabel = new Label("WORKSPACE");
        navigationLabel.getStyleClass().add("eyebrow");
        VBox navigation = new VBox(6,
                navigationButton(Page.OVERVIEW, "01", "Overview"),
                navigationButton(Page.ACCOUNTS, "02", "Accounts"),
                navigationButton(Page.TRANSACTIONS, "03", "Transactions"),
                navigationButton(Page.GOALS, "04", "Savings goals"));

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Label helpTitle = new Label("A little progress adds up.");
        helpTitle.getStyleClass().add("sidebar-note-title");
        Label helpCopy = new Label("Build steady money habits, one clear choice at a time.");
        helpCopy.getStyleClass().add("sidebar-note-copy");
        helpCopy.setWrapText(true);
        VBox note = new VBox(8, helpTitle, helpCopy);
        note.getStyleClass().add("sidebar-note");

        HBox profile = new HBox(11, avatar("Y"), new VBox(
                new Label(user.getName()), mutedLabel("Personal account")));
        profile.setAlignment(Pos.CENTER_LEFT);
        profile.getStyleClass().add("profile-row");
        sidebar.getChildren().addAll(brand, navigationLabel, navigation, spacer, note, profile);
        return sidebar;
    }

    private Button navigationButton(Page page, String number, String text) {
        Label marker = new Label(number);
        marker.getStyleClass().add("nav-marker");
        Label title = new Label(text);
        title.getStyleClass().add("nav-title");
        HBox content = new HBox(13, marker, title);
        content.setAlignment(Pos.CENTER_LEFT);

        Button button = new Button();
        button.setGraphic(content);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.getStyleClass().add("nav-button");
        button.setOnAction(event -> navigateTo(page, true));
        navigationButtons.put(page, button);
        return button;
    }

    private VBox createTopBar() {
        pageTitle = new Label();
        pageTitle.getStyleClass().add("page-title");
        pageSubtitle = new Label();
        pageSubtitle.getStyleClass().add("page-subtitle");
        VBox heading = new VBox(4, pageTitle, pageSubtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        monthLabel = new Label(period.format(MONTH_FORMAT).toUpperCase());
        monthLabel.getStyleClass().add("month-pill");
        Button previousMonth = textButton("‹");
        previousMonth.setOnAction(event -> changePeriod(period.minusMonths(1)));
        Button nextMonth = textButton("›");
        nextMonth.setOnAction(event -> changePeriod(period.plusMonths(1)));
        themeButton = textButton("☾ Night mode");
        themeButton.getStyleClass().add("theme-toggle");
        themeButton.setOnAction(event -> toggleTheme());
        Button addTransaction = primaryButton("+  Add transaction");
        addTransaction.setOnAction(event -> navigateTo(Page.TRANSACTIONS, true));
        HBox actions = new HBox(7, previousMonth, monthLabel, nextMonth, avatar("Y"));
        actions.setAlignment(Pos.CENTER);

        HBox row = new HBox(12, heading, spacer, actions, themeButton, addTransaction);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("topbar");
        return new VBox(row);
    }

    /** Apply stylesheet-based theme switching to all dashboard pages without losing data. */
    private void toggleTheme() {
        darkMode = !darkMode;
        if (currentScene != null) {
            if (darkMode) {
                if (!currentScene.getRoot().getStyleClass().contains("theme-dark"))
                    currentScene.getRoot().getStyleClass().add("theme-dark");
            } else {
                currentScene.getRoot().getStyleClass().remove("theme-dark");
            }
        }
        themeButton.setText(darkMode ? "☀ Light mode" : "☾ Night mode");
    }

    private void styleDialog(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(stylesheet);
        if (darkMode) dialog.getDialogPane().getStyleClass().add("theme-dark");
    }

    /** Changing the displayed month also changes totals and the applicable budget period. */
    private void changePeriod(YearMonth next) {
        period = next;
        analyzer.setPeriod(next);
        if (monthLabel != null) monthLabel.setText(period.format(MONTH_FORMAT).toUpperCase());
        if (pageHost != null) navigateTo(currentPage, false);
    }

    private Node createPageArea() {
        pageHost = new StackPane();
        pageHost.getStyleClass().add("page-host");

        ScrollPane scrollPane = new ScrollPane(pageHost);
        scrollPane.setFitToWidth(true);
        scrollPane.setPannable(true);
        scrollPane.getStyleClass().add("page-scroll");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        return scrollPane;
    }

    private void navigateTo(Page page, boolean animate) {
        currentPage = page;
        navigationButtons.forEach((key, button) ->
                button.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("active"), key == page));
        pageTitle.setText(page.title);
        pageSubtitle.setText(page.subtitle);

        Node content = switch (page) {
            case OVERVIEW -> createOverviewPage();
            case ACCOUNTS -> createAccountsPage();
            case TRANSACTIONS -> createTransactionsPage();
            case GOALS -> createGoalsPage();
        };
        pageHost.getChildren().setAll(content);
        if (animate) {
            content.setOpacity(0);
            FadeTransition transition = new FadeTransition(Duration.millis(220), content);
            transition.setFromValue(0);
            transition.setToValue(1);
            transition.play();
        }
    }

    private Node createOverviewPage() {
        SpendingSummary summary = manager.getSummary();
        VBox page = new VBox(22);
        page.getStyleClass().add("page-content");
        page.getChildren().addAll(
                createWelcomeCard(summary),
                createMetricRow(summary),
                createOverviewColumns(summary),
                createRecentTransactionsCard());
        return page;
    }

    private Node createWelcomeCard(SpendingSummary summary) {
        VBox message = new VBox(8);
        Label eyebrow = new Label("YOUR MONTH, IN A NUTSHELL");
        eyebrow.getStyleClass().add("hero-eyebrow");
        Label heading = new Label("Good to see you, " + user.getName() + ".");
        heading.getStyleClass().add("hero-title");
        Label copy = new Label("Here’s where your money stands this month.");
        copy.getStyleClass().add("hero-copy");
        message.getChildren().addAll(eyebrow, heading, copy);

        VBox balance = new VBox(5);
        balance.setAlignment(Pos.CENTER_RIGHT);
        Label availableCaption = new Label("NET CASH FLOW THIS MONTH");
        availableCaption.getStyleClass().add("hero-eyebrow");
        Label available = new Label(money(summary.getAvailableBalance()));
        available.getStyleClass().add("hero-balance");
        balance.getChildren().addAll(availableCaption, available);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox card = new HBox(20, message, spacer, balance);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("hero-card");
        return card;
    }

    private Node createMetricRow(SpendingSummary summary) {
        HBox row = new HBox(14,
                metricCard("Income", money(summary.getTotalIncome()), "IN", "metric-income"),
                metricCard("Spent this month", money(summary.getTotalExpenses()), "OUT", "metric-expense"),
                metricCard("Income − expenses", money(summary.getAvailableBalance()), "↗", "metric-balance"));
        row.getChildren().forEach(node -> HBox.setHgrow(node, Priority.ALWAYS));
        return row;
    }

    private Node metricCard(String title, String value, String iconText, String accentClass) {
        Label icon = new Label(iconText);
        icon.getStyleClass().addAll("metric-icon", accentClass);
        Label caption = new Label(title);
        caption.getStyleClass().add("metric-caption");
        Label amount = new Label(value);
        amount.getStyleClass().add("metric-value");
        VBox text = new VBox(8, caption, amount);
        HBox card = new HBox(14, icon, text);
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("metric-card");
        HBox.setHgrow(text, Priority.ALWAYS);
        return card;
    }

    private Node createOverviewColumns(SpendingSummary summary) {
        VBox budgetCard = createBudgetCard(summary);
        VBox alertsCard = createAlertsCard();
        GridPane columns = new GridPane();
        columns.setHgap(16);
        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(58);
        left.setHgrow(Priority.ALWAYS);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(42);
        right.setHgrow(Priority.ALWAYS);
        columns.getColumnConstraints().addAll(left, right);
        columns.add(budgetCard, 0, 0);
        columns.add(alertsCard, 1, 0);
        return columns;
    }

    private VBox createBudgetCard(SpendingSummary summary) {
        VBox card = card();
        Button addBudget = primaryButton("+ Set budget");
        addBudget.setOnAction(event -> editBudget(null));
        Button rules = textButton("Alert rules");
        rules.setOnAction(event -> configureAlertRules());
        HBox actions = new HBox(8, rules, addBudget);
        actions.setAlignment(Pos.CENTER_RIGHT);
        card.getChildren().add(sectionHeading("Your monthly budgets",
                "Choose your own category limits for " + period.format(MONTH_FORMAT) + ".", actions));

        List<Budget> currentBudgets = user.getBudgetsForPeriod(period);
        if (currentBudgets.isEmpty()) {
            card.getChildren().add(emptyLabel("No budget limits for this month. Click '+ Set budget' "
                    + "to choose a category and amount. Alerts require a budget."));
            return card;
        }
        for (Budget budget : currentBudgets) {
            BigDecimal spent = summary.getSpent(budget.getCategory());
            BigDecimal usagePercent = budget.getUsagePercentage(spent);
            double progressBar = progress(spent, budget.getLimit());
            Label category = new Label(budget.getCategory().getName());
            category.getStyleClass().add("budget-category");
            Label usage = new Label(money(spent) + "  /  " + money(budget.getLimit()));
            usage.getStyleClass().add("budget-usage");
            Label percentage = new Label(usagePercent.stripTrailingZeros().toPlainString() + "%");
            percentage.getStyleClass().add(usagePercent.compareTo(warningPercent) >= 0
                    ? "budget-percent-warn" : "budget-percent");
            Button edit = textButton("Edit");
            edit.setOnAction(event -> editBudget(budget));
            Button delete = textButton("Remove");
            delete.setOnAction(event -> deleteBudget(budget));
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox heading = new HBox(9, category, spacer, usage, percentage, edit, delete);
            heading.setAlignment(Pos.CENTER_LEFT);
            ProgressBar bar = new ProgressBar(progressBar);
            bar.getStyleClass().add("budget-progress");
            bar.setMaxWidth(Double.MAX_VALUE);
            BigDecimal remaining = budget.getRemaining(spent);
            Label remainder = mutedLabel(remaining.signum() >= 0
                    ? money(remaining) + " remaining this month"
                    : money(remaining.negate()) + " over your budget");
            VBox row = new VBox(8, heading, bar, remainder);
            row.getStyleClass().add("budget-row");
            card.getChildren().add(row);
        }
        return card;
    }

    /** Add / update a budget, including its category AND period. No fixed default limits. */
    private void editBudget(Budget existing) {
        Dialog<Budget> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle(existing == null ? "Set a category budget" : "Edit category budget");
        dialog.setHeaderText("Set your own spending limit (TND)");
        styleDialog(dialog);
        ComboBox<Category> category = new ComboBox<>(FXCollections.observableArrayList(CATEGORIES));
        category.setValue(existing == null ? CATEGORIES.get(0) : existing.getCategory());
        category.setMaxWidth(Double.MAX_VALUE);
        DatePicker month = new DatePicker(existing == null ? period.atDay(1) : existing.getPeriod().atDay(1));
        month.setMaxWidth(Double.MAX_VALUE);
        TextField limit = new TextField(existing == null ? "" : existing.getLimit().toPlainString());
        limit.setPromptText("e.g. 250.00");
        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(12);
        form.add(field("Category", category), 0, 0);
        form.add(field("Month (select any day)", month), 0, 1);
        form.add(field("Monthly limit (TND)", limit), 0, 2);
        dialog.getDialogPane().setContent(form);
        ButtonType save = new ButtonType("Save budget", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != save) return null;
            try {
                if (category.getValue() == null || month.getValue() == null)
                    throw new IllegalArgumentException("Select a category and month.");
                BigDecimal value = new BigDecimal(limit.getText().trim());
                int id = existing != null ? existing.getId()
                        : user.getBudgets().stream().mapToInt(Budget::getId).max().orElse(0) + 1;
                return new Budget(id, category.getValue(), value, YearMonth.from(month.getValue()));
            } catch (IllegalArgumentException e) {
                showError("Invalid budget: " + e.getMessage());
                return null;
            }
        });
        dialog.showAndWait().ifPresent(b -> {
            manager.createBudget(b);
            changePeriod(b.getPeriod());
        });
    }

    private void deleteBudget(Budget budget) {
        javafx.scene.control.Alert confirm = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.CONFIRMATION,
                "Delete the " + budget.getCategory().getName() + " budget for "
                        + budget.getPeriod().format(MONTH_FORMAT) + "?",
                ButtonType.YES, ButtonType.NO);
        confirm.initOwner(stage);
        if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            user.removeBudget(budget.getCategory(), budget.getPeriod());
            navigateTo(Page.OVERVIEW, false);
        }
    }

    /** Choose one of two transparent anomaly strategies and tune its threshold. */
    private void configureAlertRules() {
        Dialog<String> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle("Spending alert rules");
        dialog.setHeaderText("Choose how Danousy detects unusual spending");
        styleDialog(dialog);
        ComboBox<String> strategy = new ComboBox<>(FXCollections.observableArrayList(
                "Budget threshold", "Category average"));
        strategy.setValue(analysisMode);
        TextField warning = new TextField(warningPercent.toPlainString());
        TextField multiplier = new TextField(averageMultiplier.toPlainString());
        GridPane form = new GridPane(); form.setVgap(10); form.setHgap(10);
        form.add(field("Detection strategy", strategy), 0, 0);
        form.add(field("Budget warning at (%)", warning), 0, 1);
        form.add(field("Category average multiplier", multiplier), 0, 2);
        dialog.getDialogPane().setContent(form);
        ButtonType apply = new ButtonType("Apply rules", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(apply, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != apply) return null;
            try {
                BigDecimal pct = new BigDecimal(warning.getText().trim());
                BigDecimal factor = new BigDecimal(multiplier.getText().trim());
                if (pct.signum() <= 0 || pct.compareTo(BigDecimal.valueOf(100)) > 0 || factor.signum() <= 0)
                    throw new IllegalArgumentException("Warning must be 0-100%; multiplier must be positive.");
                warningPercent = pct;
                averageMultiplier = factor;
                analysisMode = strategy.getValue();
                return analysisMode;
            } catch (IllegalArgumentException e) {
                showError("Invalid rule settings: " + e.getMessage());
                return null;
            }
        });
        dialog.showAndWait().ifPresent(mode -> {
            analyzer.setAnalysisStrategy(mode.equals("Budget threshold")
                    ? new ThresholdAnalysis(user::getBudgets, warningPercent)
                    : new AverageSpendingAnalysis(averageMultiplier));
            navigateTo(Page.OVERVIEW, false);
        });
    }

    private VBox createAlertsCard() {
        List<Alert> alerts = analyzer.detectAnomalies();
        advisor.receiveAlerts(alerts);

        VBox card = card();
        card.getChildren().add(sectionHeading(
                "Spending check-in", alerts.isEmpty() ? "You’re doing just fine." : "A few things to look at."));
        if (alerts.isEmpty()) {
            Label icon = new Label("✓");
            icon.getStyleClass().add("calm-icon");
            Label title = new Label("All clear");
            title.getStyleClass().add("alert-title");
            Label copy = new Label(user.getBudgetsForPeriod(period).isEmpty()
                    && analysisMode.equals("Budget threshold")
                    ? "Create a budget above to enable threshold alerts."
                    : "No unusual spending detected with the selected rules.");
            copy.getStyleClass().add("alert-copy");
            copy.setWrapText(true);
            VBox message = new VBox(8, title, copy);
            VBox emptyState = new VBox(14, icon, message);
            emptyState.setAlignment(Pos.CENTER_LEFT);
            emptyState.getStyleClass().add("calm-state");
            card.getChildren().add(emptyState);
        } else {
            for (Alert alert : alerts) {
                Label severity = new Label(alert.getSeverity().toString());
                severity.getStyleClass().add("severity-pill");
                severity.getStyleClass().add(alert.getSeverity() == AlertSeverity.HIGH
                        ? "severity-high" : "severity-warning");
                Label message = new Label(alert.getMessage());
                message.getStyleClass().add("alert-copy");
                message.setWrapText(true);
                VBox alertItem = new VBox(9, severity, message);
                alertItem.getStyleClass().add("alert-item");
                card.getChildren().add(alertItem);
            }
        }
        return card;
    }

    private Node createRecentTransactionsCard() {
        VBox card = card();
        Button seeAll = textButton("See all");
        seeAll.setOnAction(event -> navigateTo(Page.TRANSACTIONS, true));
        card.getChildren().add(sectionHeading("Recent transactions", "Your latest money moves.", seeAll));

        TableView<Transaction> table = transactionTable(5);
        Label empty = new Label("Nothing here just yet. Add your first transaction to get started.");
        empty.getStyleClass().add("empty-table");
        table.setPlaceholder(empty);
        card.getChildren().add(table);
        return card;
    }

    private Node createAccountsPage() {
        VBox page = new VBox(20);
        page.getStyleClass().add("page-content");
        VBox accountsCard = card();
        Button add = primaryButton("+ Add account");
        add.setOnAction(event -> addAccount());
        accountsCard.getChildren().add(sectionHeading("Your accounts",
                "Manage sample accounts and their recorded transactions.", add));
        for (Account a : user.getAccounts()) {
            Label title = new Label(a.getName());
            title.getStyleClass().add("budget-category");
            Label balance = new Label(money(a.getBalance()));
            balance.getStyleClass().add("budget-usage");
            Label count = mutedLabel(a.getTransactions().size() + " transactions recorded");
            Region spacer = growingSpacer();
            HBox row = new HBox(12, title, spacer, balance, count);
            row.setAlignment(Pos.CENTER_LEFT);
            accountsCard.getChildren().add(row);
        }
        page.getChildren().add(accountsCard);
        return page;
    }

    private void addAccount() {
        Dialog<Account> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle("Create account");
        dialog.setHeaderText("Add a sample or personal account (no bank connection)");
        styleDialog(dialog);
        TextField name = new TextField();
        name.setPromptText("e.g. Savings account");
        TextField opening = new TextField("0.00");
        GridPane fields = new GridPane(); fields.setVgap(12);
        fields.add(field("Account name", name), 0, 0);
        fields.add(field("Starting balance (TND)", opening), 0, 1);
        dialog.getDialogPane().setContent(fields);
        ButtonType create = new ButtonType("Add account", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != create) return null;
            try {
                int next = user.getAccounts().stream().mapToInt(Account::getId).max().orElse(0) + 1;
                return new Account(next, name.getText(), new BigDecimal(opening.getText().trim()));
            } catch (IllegalArgumentException e) {
                showError("Invalid account: " + e.getMessage());
                return null;
            }
        });
        dialog.showAndWait().ifPresent(a -> {
            user.addAccount(a);
            navigateTo(Page.ACCOUNTS, false);
        });
    }

    private Node createTransactionsPage() {
        VBox page = new VBox(20);
        page.getStyleClass().add("page-content");
        page.getChildren().add(createTransactionForm());

        VBox history = card();
        history.getChildren().add(sectionHeading(
                "Transaction history", "Keep all your monthly activity in one place."));
        TableView<Transaction> table = transactionTable(0);
        table.setPlaceholder(emptyLabel("No transactions for this month yet."));
        history.getChildren().add(table);
        page.getChildren().add(history);
        return page;
    }

    private Node createTransactionForm() {
        VBox formCard = card();
        formCard.getChildren().add(sectionHeading(
                "Add a transaction", "A quick note now makes your insights smarter later."));

        TextField description = new TextField();
        description.setPromptText("e.g. Coffee with friends");
        TextField amount = new TextField();
        amount.setPromptText("0.00");
        DatePicker date = new DatePicker(period.equals(YearMonth.now()) ? LocalDate.now() : period.atDay(1));
        ComboBox<TransactionType> type = new ComboBox<>(FXCollections.observableArrayList(TransactionType.values()));
        type.setConverter(new StringConverter<>() {
            @Override
            public String toString(TransactionType value) {
                return value == null ? "" : titleCase(value.name());
            }

            @Override
            public TransactionType fromString(String value) {
                return value == null ? null : TransactionType.valueOf(value.toUpperCase());
            }
        });
        type.setValue(TransactionType.EXPENSE);
        ComboBox<Category> category = new ComboBox<>(FXCollections.observableArrayList(CATEGORIES));
        category.setValue(CATEGORIES.get(0));
        category.setMaxWidth(Double.MAX_VALUE);
        ComboBox<Account> transactionAccount = new ComboBox<>(
                FXCollections.observableArrayList(user.getAccounts()));
        transactionAccount.setValue(user.getAccounts().get(0));
        transactionAccount.setMaxWidth(Double.MAX_VALUE);

        GridPane fields = new GridPane();
        fields.setHgap(14);
        fields.setVgap(14);
        fields.getColumnConstraints().addAll(percentColumn(34), percentColumn(18),
                percentColumn(18), percentColumn(14), percentColumn(16));
        fields.add(field("Description", description), 0, 0);
        fields.add(field("Amount (TND)", amount), 1, 0);
        fields.add(field("Date", date), 2, 0);
        fields.add(field("Type", type), 3, 0);
        fields.add(field("Category", category), 4, 0);
        fields.add(field("Account", transactionAccount), 0, 1);

        Button suggest = textButton("Suggest category with AI");
        suggest.setOnAction(event -> {
            String details = description.getText().trim();
            if (details.isEmpty()) {
                showError("Enter a description before asking for a category.");
                return;
            }
            suggest.setDisable(true);
            suggest.setText("Checking category...");
            Task<Category> task = new Task<>() {
                @Override
                protected Category call() {
                    // Temporary object for categorization only: never added to an account.
                    Transaction draft = new Transaction(Integer.MAX_VALUE, BigDecimal.ONE,
                            LocalDate.now(), details, TransactionType.EXPENSE);
                    return aiCategorization.categorize(draft);
                }
            };
            task.setOnSucceeded(done -> {
                if (task.getValue() != null) category.setValue(task.getValue());
                suggest.setDisable(false);
                suggest.setText("Suggest category with AI");
            });
            task.setOnFailed(failed -> {
                suggest.setDisable(false);
                suggest.setText("Suggest category with AI");
                showError("Could not suggest a category; please choose one manually.");
            });
            startBackground(task);
        });
        Button save = primaryButton("Save transaction");
        save.setOnAction(event -> addTransaction(description, amount, date, type, category, transactionAccount));
        HBox actions = new HBox(12, suggest, save);
        actions.setAlignment(Pos.CENTER_RIGHT);
        formCard.getChildren().addAll(fields, actions);
        return formCard;
    }

    private void addTransaction(TextField description, TextField amount, DatePicker date,
                                ComboBox<TransactionType> type, ComboBox<Category> category,
                                ComboBox<Account> transactionAccount) {
        String details = description.getText().trim();
        if (details.isEmpty()) {
            showError("Add a short description for this transaction.");
            description.requestFocus();
            return;
        }

        BigDecimal value;
        try {
            value = new BigDecimal(amount.getText().trim());
        } catch (NumberFormatException exception) {
            showError("Enter a valid transaction amount.");
            amount.requestFocus();
            return;
        }
        if (value.signum() <= 0) {
            showError("The amount must be greater than zero.");
            amount.requestFocus();
            return;
        }

        LocalDate transactionDate = date.getValue();
        if (transactionDate == null) {
            showError("Choose a transaction date.");
            date.requestFocus();
            return;
        }
        if (type.getValue() == null || category.getValue() == null || transactionAccount.getValue() == null) {
            showError("Choose a transaction type, category, and account.");
            return;
        }

        int nextTransactionId = user.getAccounts().stream()
                .flatMap(a -> a.getTransactions().stream())
                .mapToInt(Transaction::getId).max().orElse(0) + 1;
        Transaction transaction = new Transaction(nextTransactionId,
                value, transactionDate, details, type.getValue());
        transaction.setCategory(category.getValue());
        manager.recordTransaction(transactionAccount.getValue(), transaction);
        changePeriod(YearMonth.from(transactionDate));
        navigateTo(Page.TRANSACTIONS, true);
    }

    private Node createGoalsPage() {
        VBox page = new VBox(20);
        page.getStyleClass().add("page-content");

        Button addGoal = primaryButton("+  Add a savings goal");
        addGoal.setOnAction(event -> addGoal());
        Button reserveButton = textButton("Safety reserve: " + money(advisor.getMonthlySafetyReserve()));
        reserveButton.setOnAction(event -> editMonthlyReserve());
        HBox intro = new HBox(16,
                new VBox(5, new Label("Your future, one goal at a time."),
                        mutedLabel("Set a target and get a practical plan to reach it.")),
                growingSpacer(), reserveButton, addGoal);
        intro.getStyleClass().add("goal-intro");
        intro.setAlignment(Pos.CENTER_LEFT);
        page.getChildren().add(intro);
        Label reserveNote = mutedLabel("Safety reserve protects money for bills and other commitments. "
                + "Cash-flow projections are not proof you can safely transfer that amount.");
        reserveNote.setWrapText(true);
        page.getChildren().add(reserveNote);

        if (user.getGoals().isEmpty()) {
            VBox emptyCard = card();
            Label mark = new Label("G");
            mark.getStyleClass().add("goal-empty-mark");
            Label title = new Label("Make room for something you’re saving for.");
            title.getStyleClass().add("card-title");
            Label copy = new Label("Add a goal and Danousy will turn your budget into a simple monthly plan.");
            copy.getStyleClass().add("body-copy");
            copy.setWrapText(true);
            VBox message = new VBox(8, title, copy);
            VBox state = new VBox(14, mark, message);
            state.setAlignment(Pos.CENTER_LEFT);
            emptyCard.getChildren().add(state);
            page.getChildren().add(emptyCard);
        } else {
            GridPane goals = new GridPane();
            goals.setHgap(16);
            goals.setVgap(16);
            goals.getColumnConstraints().addAll(percentColumn(50), percentColumn(50));
            for (int i = 0; i < user.getGoals().size(); i++) {
                goals.add(goalCard(user.getGoals().get(i)), i % 2, i / 2);
            }
            page.getChildren().add(goals);
        }

        VBox advice = card();
        advice.getChildren().add(sectionHeading(
                "Your next best steps", "Small, thoughtful changes add up."));
        if (user.getGoals().isEmpty()) {
            advice.getChildren().add(emptyLabel("Add a savings goal to get tailored suggestions."));
        } else {
            Label status = mutedLabel(AIServiceFactory.isConfigured()
                    ? AIServiceFactory.providerName() + " configured; offline fallback is enabled if the API fails."
                    : "Offline mode. Set GEMINI_API_KEY or OPENAI_API_KEY to enable AI advice.");
            ComboBox<FinancialGoal> goalChoice = new ComboBox<>();
            goalChoice.getItems().setAll(user.getGoals());
            goalChoice.getSelectionModel().selectLast();
            goalChoice.setConverter(new StringConverter<>() {
                @Override public String toString(FinancialGoal goal) {
                    return goal == null ? "" : goal.getName() + " (due "
                            + (goal.getDeadline() == null ? "not set" : goal.getDeadline()) + ")";
                }
                @Override public FinancialGoal fromString(String value) { return null; }
            });
            goalChoice.setMaxWidth(Double.MAX_VALUE);
            Button generate = primaryButton("Generate savings advice");
            VBox suggestions = new VBox(10);
            advice.getChildren().addAll(field("Choose a savings goal", goalChoice), status, generate, suggestions);
            generate.setOnAction(event -> {
                FinancialGoal selected = goalChoice.getValue();
                if (selected == null) return;
                generate.setDisable(true);
                status.setText("Preparing personalized recommendations...");
                suggestions.getChildren().clear();
                Task<List<SavingSuggestion>> task = new Task<>() {
                    @Override protected List<SavingSuggestion> call() {
                        SpendingSummary summary = manager.getSummary();
                        List<Alert> alerts = analyzer.detectAnomalies();
                        advisor.receiveAlerts(alerts);
                        return advisor.generateAdvice(selected, summary);
                    }
                };
                task.setOnSucceeded(done -> {
                    generate.setDisable(false);
                    status.setText("Suggestions use " + period.format(MONTH_FORMAT)
                            + " transactions, the selected goal deadline, your reserve, and detected alerts.");
                    for (SavingSuggestion suggestion : task.getValue()) {
                        Label detail = new Label(suggestion.toString());
                        detail.getStyleClass().add("advice-line");
                        detail.setWrapText(true);
                        suggestions.getChildren().add(detail);
                    }
                });
                task.setOnFailed(failed -> {
                    generate.setDisable(false);
                    status.setText("Advice unavailable. Review the error in the terminal.");
                });
                startBackground(task);
            });
        }
        page.getChildren().add(advice);
        return page;
    }

    private Node goalCard(FinancialGoal goal) {
        VBox card = card();
        Label title = new Label(goal.getName());
        title.getStyleClass().add("card-title");
        Label percentage = new Label(goal.getProgress().stripTrailingZeros().toPlainString() + "%");
        percentage.getStyleClass().add("goal-percent");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox heading = new HBox(12, title, spacer, percentage);
        heading.setAlignment(Pos.CENTER_LEFT);

        Label saved = new Label(money(goal.getSavedAmount()) + " saved");
        saved.getStyleClass().add("budget-usage");
        Label target = new Label("of " + money(goal.getTargetAmount()));
        target.getStyleClass().add("budget-usage");
        HBox amounts = new HBox(6, saved, target);
        amounts.setAlignment(Pos.CENTER_LEFT);

        ProgressBar progress = new ProgressBar(Math.min(1, Math.max(0, goal.getProgress().doubleValue() / 100)));
        progress.getStyleClass().add("goal-progress");
        progress.setMaxWidth(Double.MAX_VALUE);
        Button addSavings = textButton("+ Add savings");
        addSavings.setOnAction(event -> contributeToGoal(goal));
        Label deadlineLabel = mutedLabel(goal.getDeadline() == null ? "No deadline — set one to plan monthly"
                : "Due " + goal.getDeadline().format(DATE_FORMAT)
                    + " · " + (goal.getMonthsRemaining(LocalDate.now()) == 0
                            ? "Overdue — extend to continue" : "monthly plan updates when extended"));
        Button extend = textButton(goal.getDeadline() == null ? "Set deadline" : "Extend deadline");
        extend.setOnAction(event -> extendGoalDeadline(goal));
        HBox actions = new HBox(12, addSavings, extend);
        card.getChildren().addAll(heading, progress, amounts, deadlineLabel, actions);
        return card;
    }

    /** User can increase the target date at any time; all advice recalculates from it. */
    private void extendGoalDeadline(FinancialGoal goal) {
        Dialog<LocalDate> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle("Adjust goal deadline");
        dialog.setHeaderText("Choose a later date for " + goal.getName());
        styleDialog(dialog);
        DatePicker datePicker = new DatePicker(goal.getDeadline());
        datePicker.setPromptText("Target deadline");
        dialog.getDialogPane().setContent(field("Extended deadline", datePicker));
        ButtonType confirm = new ButtonType("Save deadline", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(confirm, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != confirm) return null;
            try {
                LocalDate proposed = datePicker.getValue();
                if (proposed == null || !proposed.isAfter(LocalDate.now()))
                    throw new IllegalArgumentException("Pick a future date.");
                if (goal.getDeadline() != null && !proposed.isAfter(goal.getDeadline()))
                    throw new IllegalArgumentException("An extension must be later than the current deadline.");
                return proposed;
            } catch (IllegalArgumentException ex) {
                showError(ex.getMessage());
                return null;
            }
        });
        dialog.showAndWait().ifPresent(next -> {
            goal.extendDeadline(next);
            navigateTo(Page.GOALS, false);
        });
    }

    /** Reserve for rent, bills or emergencies; recorded cash-flow may omit these obligations. */
    private void editMonthlyReserve() {
        Dialog<BigDecimal> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle("Monthly safety reserve");
        dialog.setHeaderText("How much should Danousy leave untouched each month?");
        styleDialog(dialog);
        TextField input = new TextField(advisor.getMonthlySafetyReserve().toPlainString());
        input.setPromptText("e.g. 400.00");
        dialog.getDialogPane().setContent(field("Reserve for unpaid bills and other commitments (TND)", input));
        ButtonType save = new ButtonType("Save reserve", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != save) return null;
            try {
                BigDecimal value = new BigDecimal(input.getText().trim());
                if (value.signum() < 0) throw new IllegalArgumentException("Reserve cannot be negative.");
                return value;
            } catch (IllegalArgumentException ex) {
                showError("Invalid reserve: " + ex.getMessage());
                return null;
            }
        });
        dialog.showAndWait().ifPresent(reserve -> {
            advisor.setMonthlySafetyReserve(reserve);
            navigateTo(Page.GOALS, false);
        });
    }

    /** A goal only advances after the user explicitly records a contribution. */
    private void contributeToGoal(FinancialGoal goal) {
        Dialog<BigDecimal> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle("Record goal savings");
        dialog.setHeaderText("How much have you saved toward " + goal.getName() + "?");
        styleDialog(dialog);
        TextField amount = new TextField();
        amount.setPromptText("Amount in TND");
        dialog.getDialogPane().setContent(field("New savings contribution", amount));
        ButtonType save = new ButtonType("Add savings", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != save) return null;
            try {
                BigDecimal value = new BigDecimal(amount.getText().trim());
                if (value.signum() <= 0) throw new IllegalArgumentException("Enter a positive contribution.");
                return value;
            } catch (IllegalArgumentException e) {
                showError("Invalid savings amount: " + e.getMessage());
                return null;
            }
        });
        dialog.showAndWait().ifPresent(value -> {
            goal.addSavings(value);
            navigateTo(Page.GOALS, false);
        });
    }

    private void addGoal() {
        Dialog<FinancialGoal> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle("Create a savings goal");
        dialog.setHeaderText("What would you love to save for?");
        styleDialog(dialog);
        dialog.getDialogPane().getStyleClass().add("goal-dialog");

        TextField name = new TextField();
        name.setPromptText("e.g. A weekend away");
        TextField target = new TextField();
        target.setPromptText("0.00");
        TextField saved = new TextField("0.00");
        DatePicker deadline = new DatePicker();
        deadline.setPromptText("Choose your target date");
        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(12);
        form.add(field("Goal name", name), 0, 0);
        form.add(field("Target amount (TND)", target), 0, 1);
        form.add(field("Already saved (TND)", saved), 0, 2);
        form.add(field("Deadline (required, after today)", deadline), 0, 3);
        dialog.getDialogPane().setContent(form);

        ButtonType create = new ButtonType("Create goal", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);
        dialog.setResultConverter(button -> {
            if (button != create) return null;
            String goalName = name.getText().trim();
            if (goalName.isEmpty()) {
                showError("Enter a name for your goal.");
                return null;
            }
            try {
                BigDecimal targetAmount = new BigDecimal(target.getText().trim());
                BigDecimal savedAmount = new BigDecimal(saved.getText().trim());
                if (targetAmount.signum() <= 0 || savedAmount.signum() < 0) {
                    showError("The target must be greater than zero and savings cannot be negative.");
                    return null;
                }
                if (deadline.getValue() == null || !deadline.getValue().isAfter(LocalDate.now())) {
                    showError("Choose a deadline after today.");
                    return null;
                }
                return new FinancialGoal(user.getGoals().stream().mapToInt(FinancialGoal::getId)
                                .max().orElse(0) + 1,
                        goalName, targetAmount, savedAmount, deadline.getValue());
            } catch (NumberFormatException exception) {
                showError("Enter valid amounts for the target and current savings.");
                return null;
            }
        });
        dialog.showAndWait().ifPresent(goal -> {
            user.addGoal(goal);
            navigateTo(Page.GOALS, true);
        });
    }

    private TableView<Transaction> transactionTable(int rowCount) {
        ObservableList<Transaction> items = FXCollections.observableArrayList(
                user.getAccounts().stream().flatMap(a -> a.getTransactions().stream())
                        .filter(transaction -> YearMonth.from(transaction.getDate()).equals(period))
                        .toList());
        TableView<Transaction> table = new TableView<>(items);
        table.getStyleClass().add("transaction-table");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(emptyLabel("No transactions for this month yet."));
        table.setFixedCellSize(42);
        table.setPrefHeight(rowCount > 0 ? 42 * (rowCount + 1) + 38 : 360);
        table.setMinHeight(rowCount > 0 ? 42 * (rowCount + 1) + 38 : 250);
        table.setRowFactory(view -> new TableRow<>() {
            @Override
            protected void updateItem(Transaction item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("income-row", "expense-row");
                if (!empty && item != null) {
                    getStyleClass().add(item.getType() == TransactionType.INCOME
                            ? "income-row" : "expense-row");
                }
            }
        });

        table.getColumns().add(column("Date", transaction -> transaction.getDate().format(DATE_FORMAT)));
        table.getColumns().add(column("Description", Transaction::getDescription));
        table.getColumns().add(column("Account", this::accountNameForTransaction));
        table.getColumns().add(column("Category", transaction -> transaction.getCategory() == null
                ? "Uncategorized" : transaction.getCategory().getName()));
        table.getColumns().add(column("Type", transaction -> titleCase(transaction.getType().name())));
        TableColumn<Transaction, String> amount = column("Amount",
                transaction -> (transaction.getType() == TransactionType.INCOME ? "+ " : "− ")
                        + money(transaction.getAmount()));
        amount.setCellFactory(column -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                getStyleClass().removeAll("income-amount", "expense-amount");
                if (!empty && getTableRow() != null && getTableRow().getItem() != null) {
                    getStyleClass().add(getTableRow().getItem().getType() == TransactionType.INCOME
                            ? "income-amount" : "expense-amount");
                }
            }
        });
        table.getColumns().add(amount);
        return table;
    }

    private String accountNameForTransaction(Transaction transaction) {
        for (Account a : user.getAccounts()) {
            if (a.getTransactions().contains(transaction)) return a.getName();
        }
        return "Unknown";
    }

    private static TableColumn<Transaction, String> column(
            String title, Function<Transaction, String> value) {
        TableColumn<Transaction, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }

    private VBox card() {
        VBox card = new VBox(18);
        card.getStyleClass().add("surface-card");
        return card;
    }

    private Node sectionHeading(String title, String subtitle) {
        return sectionHeading(title, subtitle, null);
    }

    private Node sectionHeading(String title, String subtitle, Node action) {
        Label heading = new Label(title);
        heading.getStyleClass().add("card-title");
        Label detail = new Label(subtitle);
        detail.getStyleClass().add("card-subtitle");
        VBox copy = new VBox(4, heading, detail);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(12, copy, spacer);
        row.setAlignment(Pos.CENTER_LEFT);
        if (action != null) row.getChildren().add(action);
        return row;
    }

    private VBox field(String label, Node control) {
        Label caption = new Label(label);
        caption.getStyleClass().add("field-label");
        VBox wrapper = new VBox(7, caption, control);
        wrapper.getStyleClass().add("field-group");
        VBox.setVgrow(control, Priority.NEVER);
        return wrapper;
    }

    private static ColumnConstraints percentColumn(double percent) {
        ColumnConstraints column = new ColumnConstraints();
        column.setPercentWidth(percent);
        column.setHgrow(Priority.ALWAYS);
        return column;
    }

    private static Button primaryButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("primary-button");
        return button;
    }

    private static Button textButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("text-button");
        return button;
    }

    private static StackPane avatar(String initials) {
        Label label = new Label(initials);
        label.getStyleClass().add("avatar-label");
        StackPane avatar = new StackPane(label);
        avatar.getStyleClass().add("avatar");
        avatar.setMinSize(38, 38);
        avatar.setPrefSize(38, 38);
        return avatar;
    }

    private static Label mutedLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted-label");
        return label;
    }

    private static Label emptyLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("empty-state-copy");
        label.setWrapText(true);
        return label;
    }

    private static Region growingSpacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    private void showError(String message) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.ERROR);
        alert.initOwner(stage);
        alert.setTitle("Check your entry");
        alert.setHeaderText(null);
        alert.setContentText(message);
        styleDialog(alert);
        alert.showAndWait();
    }

    /** Keep blocking network operations away from the JavaFX application thread. */
    private static void startBackground(Task<?> task) {
        Thread worker = new Thread(task, "danousy-ai-request");
        worker.setDaemon(true);
        worker.start();
    }

    private static double progress(BigDecimal spent, BigDecimal limit) {
        if (limit.signum() <= 0) return 0;
        double value = spent.divide(limit, 4, RoundingMode.HALF_UP).doubleValue();
        return Math.min(1, Math.max(0, value));
    }

    private static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TND";
    }

    private static String titleCase(String text) {
        return text.charAt(0) + text.substring(1).toLowerCase();
    }

    private enum Page {
        OVERVIEW("Overview", "Your money, at a glance."),
        ACCOUNTS("Accounts", "Manage your sample accounts."),
        TRANSACTIONS("Transactions", "Keep every money move in view."),
        GOALS("Savings goals", "Make your next big thing feel closer.");

        private final String title;
        private final String subtitle;

        Page(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }
    }
}
