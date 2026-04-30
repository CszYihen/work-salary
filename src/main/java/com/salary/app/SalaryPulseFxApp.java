package com.salary.app;

import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalTime;
import java.util.prefs.Preferences;

public class SalaryPulseFxApp extends Application {
    private final SalaryCalculator calculator = new SalaryCalculator();
    private final Preferences prefs = Preferences.userRoot().node("com/salary/pulse");

    private ComboBox<String> modeBox;
    private TextField salaryField;
    private TextField workDaysField;
    private TextField workHoursField;
    private TextField startTimeField;
    private TextField endTimeField;
    private CheckBox lunchBreakEnabledCheck;
    private TextField lunchStartField;
    private TextField lunchEndField;
    private CheckBox compactModeCheck;
    private ComboBox<String> restPatternBox;
    private Slider opacitySlider;
    private Label opacityValueLabel;

    private Label perSecondLabel;
    private Label perMinuteLabel;
    private Label perHourLabel;
    private Label todayEarnedLabel;
    private Label compactTodayEarnedLabel;
    private Label monthSummaryLabel;
    private Label statusLabel;

    private VBox dashboardPane;
    private VBox settingsPane;
    private VBox metricsCard;
    private Button copyBtn;
    private HBox tabBar;
    private HBox titleBar;
    private VBox compactWidget;
    private StackPane content;
    private BorderPane rootPane;
    private VBox expandedTop;
    private Label expandedBottom;

    private Stage stage;
    private Timeline timeline;
    private SystemTray systemTray;
    private TrayIcon trayIconRef;
    private double dragOffsetX;
    private double dragOffsetY;

    @Override
    public void start(Stage primaryStage) {
        Platform.setImplicitExit(false);
        this.stage = primaryStage;
        stage.initStyle(StageStyle.TRANSPARENT);

        rootPane = new BorderPane();
        rootPane.setPadding(Insets.EMPTY);
        rootPane.setStyle("-fx-background-color: transparent;");

        titleBar = buildTitleBar();
        tabBar = buildTabBar();
        dashboardPane = buildDashboardPane();
        settingsPane = buildSettingsPane();
        compactWidget = buildCompactWidget();
        content = new StackPane(dashboardPane, settingsPane, compactWidget);
        showDashboard();

        statusLabel = new Label("准备就绪");
        statusLabel.setStyle("-fx-text-fill: #f8fafc; -fx-font-size: 11px; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.75), 2, 0.4, 0, 1);");
        monthSummaryLabel = new Label("本月工作天：计算中...");
        monthSummaryLabel.setStyle("-fx-text-fill: #f8fafc; -fx-font-size: 11px; -fx-font-weight: 700; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.75), 2, 0.4, 0, 1);");

        rootPane.setTop(new VBox(8, titleBar, tabBar));
        rootPane.setCenter(content);
        rootPane.setBottom(new VBox(2, monthSummaryLabel, statusLabel));

        Scene scene = new Scene(rootPane, 320, 220);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        stage.setScene(scene);
        stage.setAlwaysOnTop(true);

        loadConfig();
        updateMetrics();
        startTicker();
        moveToBottomRight();
        setupTray();

        stage.iconifiedProperty().addListener((obs, ov, nv) -> {
            if (Boolean.TRUE.equals(nv)) {
                stage.setIconified(false);
                hideToTray();
            }
        });

        stage.setOnCloseRequest(e -> {
            e.consume();
            stage.hide();
        });

        stage.show();
        Platform.runLater(() -> {
            stage.setAlwaysOnTop(true);
            stage.toFront();
            stage.requestFocus();
        });
    }

    private HBox buildTitleBar() {
        Label title = new Label("工资看板");
        title.setStyle("-fx-text-fill:#e2e8f0;-fx-font-size:14px;-fx-font-weight:700;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button compactBtn = new Button("紧凑");
        styleCompactHeaderBtn(compactBtn);
        compactBtn.setOnAction(e -> {
            compactModeCheck.setSelected(!compactModeCheck.isSelected());
            applyCompactMode();
            saveConfig();
        });

        Button closeBtn = new Button("✕");
        styleHeaderBtn(closeBtn);
        closeBtn.setOnAction(e -> hideToTray());

        HBox bar = new HBox(6, title, spacer, compactBtn, closeBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(4, 6, 4, 6));
        bar.setStyle("-fx-background-color: rgba(30,41,59,0.95); -fx-background-radius: 6;");
        return bar;
    }

    private HBox buildTabBar() {
        Button dashboardBtn = new Button("仪表盘");
        Button settingsBtn = new Button("设置");
        styleActionButton(dashboardBtn);
        styleActionButton(settingsBtn);
        dashboardBtn.setOnAction(e -> showDashboard());
        settingsBtn.setOnAction(e -> showSettings());
        HBox bar = new HBox(8, dashboardBtn, settingsBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(0, 0, 0, 8));
        return bar;
    }

    private VBox buildDashboardPane() {
        perSecondLabel = metricLabel("每秒", "¥0.00");
        perMinuteLabel = metricLabel("每分钟", "¥0.00");
        perHourLabel = metricLabel("每小时", "¥0.00");

        Label todayTitle = new Label("今日已赚");
        todayTitle.setStyle("-fx-text-fill: #bfdbfe; -fx-font-size: 11px; -fx-font-weight: 700;");
        todayEarnedLabel = new Label("¥0.00");
        todayEarnedLabel.setStyle("-fx-text-fill: #f8fafc; -fx-font-size: 24px; -fx-font-weight: 800;");

        VBox todayCard = new VBox(2, todayTitle, todayEarnedLabel);
        todayCard.setPadding(new Insets(6, 8, 6, 8));
        todayCard.setStyle("-fx-background-color: linear-gradient(to right, #1d4ed8, #2563eb); -fx-background-radius: 8;");

        metricsCard = new VBox(2, perSecondLabel, perMinuteLabel, perHourLabel);
        metricsCard.setPadding(new Insets(6, 8, 6, 8));
        metricsCard.setStyle("-fx-background-color: rgba(30,41,59,0.9); -fx-background-radius: 8;");

        copyBtn = new Button("复制今日已赚");
        styleActionButton(copyBtn);
        copyBtn.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(todayEarnedLabel.getText());
            Clipboard.getSystemClipboard().setContent(content);
            setStatus("已复制今日已赚");
        });

        Button compactBtn = new Button("紧凑模式");
        styleActionButton(compactBtn);
        compactBtn.setOnAction(e -> {
            compactModeCheck.setSelected(true);
            applyCompactMode();
            saveConfig();
            setStatus("已切换到紧凑模式");
        });

        HBox actionRow = new HBox(6, copyBtn, compactBtn);
        VBox panel = new VBox(6, todayCard, metricsCard, actionRow);
        panel.setPadding(new Insets(8));
        panel.setFillWidth(true);
        panel.setMaxWidth(Double.MAX_VALUE);
        return panel;
    }

    private VBox buildCompactWidget() {
        Label title = new Label("今日已赚");
        title.setStyle("-fx-text-fill: #bfdbfe; -fx-font-size: 10px; -fx-font-weight: 700;");
        compactTodayEarnedLabel = new Label("¥0.00");
        compactTodayEarnedLabel.setStyle("-fx-text-fill: #f8fafc; -fx-font-size: 20px; -fx-font-weight: 800;");

        VBox widget = new VBox(1, title, compactTodayEarnedLabel);
        widget.setPadding(new Insets(2, 5, 2, 5));
        widget.setMaxWidth(Region.USE_PREF_SIZE);
        widget.setMaxHeight(Region.USE_PREF_SIZE);
        widget.setStyle("-fx-background-color: rgba(37,99,235,0.92); -fx-background-radius: 8; -fx-border-color: transparent; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.10), 3, 0.08, 0, 1);");
        installCompactWidgetInteractions(widget);
        return widget;
    }

    private VBox buildSettingsPane() {
        modeBox = new ComboBox<>();
        modeBox.getItems().addAll("月薪", "日薪");

        salaryField = new TextField();
        workDaysField = new TextField();
        workHoursField = new TextField();
        startTimeField = new TextField();
        endTimeField = new TextField();
        lunchBreakEnabledCheck = new CheckBox("启用午休扣除");
        lunchBreakEnabledCheck.setStyle("-fx-text-fill: #cbd5e1;");
        lunchStartField = new TextField();
        lunchEndField = new TextField();
        compactModeCheck = new CheckBox("紧凑模式");
        compactModeCheck.setStyle("-fx-text-fill: #cbd5e1;");
        restPatternBox = new ComboBox<>();
        restPatternBox.getItems().addAll("双休", "单休", "无休");

        opacitySlider = new Slider(0.55, 1.0, 1.0);
        opacityValueLabel = new Label();
        opacityValueLabel.setStyle("-fx-text-fill: #cbd5e1;");

        opacitySlider.valueProperty().addListener((obs, ov, nv) -> {
            stage.setOpacity(nv.doubleValue());
            opacityValueLabel.setText((int) Math.round(nv.doubleValue() * 100) + "%");
        });

        lunchBreakEnabledCheck.setOnAction(e -> updateLunchInputState());
        compactModeCheck.setOnAction(e -> {
            applyCompactMode();
            saveConfig();
        });

        GridPane g = new GridPane();
        g.setHgap(8);
        g.setVgap(8);
        g.add(rowLabel("模式"), 0, 0); g.add(modeBox, 1, 0);
        g.add(rowLabel("薪资"), 0, 1); g.add(salaryField, 1, 1);
        g.add(rowLabel("月工作天"), 0, 2); g.add(workDaysField, 1, 2);
        g.add(rowLabel("日工时"), 0, 3); g.add(workHoursField, 1, 3);
        g.add(rowLabel("上班"), 0, 4); g.add(startTimeField, 1, 4);
        g.add(rowLabel("下班"), 0, 5); g.add(endTimeField, 1, 5);
        g.add(rowLabel("休息制度"), 0, 6); g.add(restPatternBox, 1, 6);
        g.add(lunchBreakEnabledCheck, 1, 7);
        g.add(rowLabel("午休开始"), 0, 8); g.add(lunchStartField, 1, 8);
        g.add(rowLabel("午休结束"), 0, 9); g.add(lunchEndField, 1, 9);

        HBox opacityBox = new HBox(8, rowLabel("透明度"), opacitySlider, opacityValueLabel);
        opacityBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(opacitySlider, Priority.ALWAYS);

        Button saveBtn = new Button("保存设置");
        styleActionButton(saveBtn);
        saveBtn.setOnAction(e -> {
            saveConfig();
            updateMetrics();
            setStatus("设置已保存");
        });

        VBox card = new VBox(10, g, compactModeCheck, opacityBox, saveBtn);
        card.setPadding(new Insets(12));
        card.setStyle("-fx-background-color: rgba(30,41,59,0.9); -fx-background-radius: 14;");

        ScrollPane scroll = new ScrollPane(card);
        scroll.setFitToWidth(true);
        scroll.setPannable(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        scroll.viewportBoundsProperty().addListener((o, a, b) -> card.setPrefWidth(Math.max(0, b.getWidth() - 2)));

        VBox wrapper = new VBox(scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        wrapper.setMaxHeight(Double.MAX_VALUE);
        return wrapper;
    }

    private void startTicker() {
        timeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateMetrics()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
    }

    private void updateMetrics() {
        SalaryConfig config = parseConfig();
        Instant now = Instant.now();
        SalaryCalculator.MonthWorkdaySummary summary = calculator.summarizeCurrentMonth(config, now);
        if (workDaysField != null) {
            String current = workDaysField.getText() == null ? "" : workDaysField.getText().trim();
            String computed = String.valueOf(summary.workdays());
            if (!computed.equals(current)) {
                workDaysField.setText(computed);
            }
        }
        SalaryMetrics m = calculator.calculate(parseConfig(), now, now);
        animateMetric(perSecondLabel, "每秒：¥" + fmt(m.perSecond()));
        animateMetric(perMinuteLabel, "每分钟：¥" + fmt(m.perMinute()));
        animateMetric(perHourLabel, "每小时：¥" + fmt(m.perHour()));
        animateMetric(todayEarnedLabel, "¥" + fmt(m.todayEarned()));
        animateMetric(compactTodayEarnedLabel, "¥" + fmt(m.todayEarned()));
        if (monthSummaryLabel != null) {
            if (compactModeCheck != null && compactModeCheck.isSelected()) {
                monthSummaryLabel.setText("");
                monthSummaryLabel.setManaged(false);
                monthSummaryLabel.setVisible(false);
            } else {
                monthSummaryLabel.setText(String.format("本月工作天：%d | 休息日：%d | 法定假日：%d | 制度：%s", summary.workdays(), summary.weeklyRestDays(), summary.statutoryHolidays(), summary.restPattern()));
                monthSummaryLabel.setManaged(true);
                monthSummaryLabel.setVisible(true);
            }
        }
    }

    private void animateMetric(Label label, String newText) {
        if (label == null || newText.equals(label.getText())) return;
        label.setText(newText);
        ScaleTransition s = new ScaleTransition(Duration.millis(150), label);
        s.setFromX(1.0); s.setToX(1.02); s.setFromY(1.0); s.setToY(1.02); s.setAutoReverse(true); s.setCycleCount(2);
        FadeTransition f = new FadeTransition(Duration.millis(150), label);
        f.setFromValue(0.8); f.setToValue(1.0);
        s.play(); f.play();
    }

    private void hideToTray() {
        Platform.runLater(() -> {
            stage.setIconified(false);
            stage.hide();
            setStatus("已最小化到托盘");
        });
    }

    private void showWindowFromTray() {
        try {
            stage.show();
            stage.setIconified(false);
            stage.setAlwaysOnTop(true);
            if (compactModeCheck != null && compactModeCheck.isSelected()) {
                stage.sizeToScene();
                stage.setX(Screen.getPrimary().getVisualBounds().getMaxX() - stage.getWidth() - 12);
                stage.setY(Screen.getPrimary().getVisualBounds().getMaxY() - stage.getHeight() - 12);
            } else {
                moveToBottomRight();
            }
            stage.toFront();
            stage.requestFocus();
            setStatus("已从托盘恢复");
        } catch (Exception ex) {
            setStatus("恢复失败: " + ex.getMessage());
        }
    }

    private void showFullFromTray() {
        if (compactModeCheck != null) {
            compactModeCheck.setSelected(false);
            applyCompactMode();
            saveConfig();
        }
        showDashboard();
        showWindowFromTray();
    }

    private void showCompactFromTray() {
        if (compactModeCheck != null) {
            compactModeCheck.setSelected(true);
            applyCompactMode();
            saveConfig();
        }
        showWindowFromTray();
    }

    private void setupTray() {
        if (!SystemTray.isSupported()) {
            setStatus("当前系统不支持托盘");
            return;
        }
        try {
            systemTray = SystemTray.getSystemTray();
            BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setColor(new Color(15, 23, 42));
            g.fillRect(0, 0, 16, 16);
            g.setColor(new Color(59, 130, 246));
            g.fillOval(3, 3, 10, 10);
            g.dispose();

            PopupMenu menu = new PopupMenu();
            MenuItem showHide = new MenuItem("Show / Hide");
            MenuItem showFull = new MenuItem("Show Full");
            MenuItem exit = new MenuItem("Exit");

            showHide.addActionListener(e -> Platform.runLater(() -> {
                if (stage.isShowing()) {
                    stage.hide();
                } else {
                    showWindowFromTray();
                }
            }));
            showFull.addActionListener(e -> Platform.runLater(this::showFullFromTray));
            exit.addActionListener(e -> {
                if (systemTray != null && trayIconRef != null) systemTray.remove(trayIconRef);
                Platform.exit();
                System.exit(0);
            });

            menu.add(showHide);
            menu.add(showFull);
            menu.addSeparator();
            menu.add(exit);

            trayIconRef = new TrayIcon(img, "Salary Pulse", menu);
            trayIconRef.setImageAutoSize(true);
            trayIconRef.addActionListener(e -> Platform.runLater(() -> {
                if (stage.isShowing()) {
                    stage.hide();
                } else {
                    showWindowFromTray();
                }
            }));
            trayIconRef.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    Platform.runLater(() -> {
                        if (stage.isShowing()) {
                            stage.hide();
                        } else {
                            showWindowFromTray();
                        }
                    });
                }
            });
            trayIconRef.setToolTip("工资看板");
            systemTray.add(trayIconRef);
            setStatus("托盘已就绪");
        } catch (Exception ex) {
            setStatus("托盘初始化失败");
        }
    }

    private SalaryConfig parseConfig() {
        return new SalaryConfig(
                modeBox.getValue(),
                parseDecimal(salaryField.getText(), BigDecimal.ZERO),
                restPatternBox.getValue(),
                parseDecimal(workDaysField.getText(), new BigDecimal("21.75")),
                parseDecimal(workHoursField.getText(), new BigDecimal("8")),
                parseTime(startTimeField.getText(), LocalTime.of(9, 0)),
                parseTime(endTimeField.getText(), LocalTime.of(18, 0)),
                lunchBreakEnabledCheck.isSelected(),
                parseTime(lunchStartField.getText(), LocalTime.of(12, 0)),
                parseTime(lunchEndField.getText(), LocalTime.of(13, 30)),
                compactModeCheck.isSelected()
        );
    }

    private void loadConfig() {
        modeBox.setValue(prefs.get("mode", "月薪"));
        salaryField.setText(prefs.get("salary", "12000"));
        workDaysField.setText(prefs.get("workDays", ""));
        workHoursField.setText(prefs.get("workHours", "8"));
        startTimeField.setText(prefs.get("start", "09:00"));
        endTimeField.setText(prefs.get("end", "18:00"));
        restPatternBox.setValue(prefs.get("restPattern", "双休"));
        lunchBreakEnabledCheck.setSelected(prefs.getBoolean("lunchEnabled", true));
        lunchStartField.setText(prefs.get("lunchStart", "12:00"));
        lunchEndField.setText(prefs.get("lunchEnd", "13:30"));
        compactModeCheck.setSelected(prefs.getBoolean("compact", false));
        restPatternBox.setValue(prefs.get("restPattern", "双休"));
        double opacity = prefs.getDouble("opacity", 1.0);
        stage.setOpacity(opacity);
        opacitySlider.setValue(opacity);
        opacityValueLabel.setText((int) Math.round(opacity * 100) + "%");
        updateLunchInputState();
        normalizeWorkDaysField();
        applyCompactMode();
    }

    private void saveConfig() {
        prefs.put("mode", modeBox.getValue());
        prefs.put("salary", salaryField.getText());
        prefs.put("workDays", workDaysField.getText());
        prefs.put("workHours", workHoursField.getText());
        prefs.put("start", startTimeField.getText());
        prefs.put("end", endTimeField.getText());
        prefs.put("restPattern", restPatternBox.getValue());
        prefs.putBoolean("lunchEnabled", lunchBreakEnabledCheck.isSelected());
        prefs.put("lunchStart", lunchStartField.getText());
        prefs.put("lunchEnd", lunchEndField.getText());
        prefs.putBoolean("compact", compactModeCheck.isSelected());
        prefs.putDouble("opacity", opacitySlider.getValue());
    }

    private void normalizeWorkDaysField() {
        if (workDaysField == null) return;
        String current = workDaysField.getText() == null ? "" : workDaysField.getText().trim();
        if (current.isEmpty()) {
            SalaryCalculator.MonthWorkdaySummary summary = calculator.summarizeCurrentMonth(parseConfig(), Instant.now());
            workDaysField.setText(String.valueOf(summary.workdays()));
        }
    }

    private void applyCompactMode() {
        boolean compact = compactModeCheck.isSelected();
        if (compact) {
            showDashboard();
            tabBar.setVisible(false);
            tabBar.setManaged(false);
            dashboardPane.setVisible(false);
            dashboardPane.setManaged(false);
            settingsPane.setVisible(false);
            settingsPane.setManaged(false);
            if (compactWidget != null) {
                compactWidget.setVisible(true);
                compactWidget.setManaged(true);
            }
            titleBar.setVisible(false);
            titleBar.setManaged(false);
            statusLabel.setVisible(false);
            statusLabel.setManaged(false);
            rootPane.setPadding(Insets.EMPTY);
            stage.sizeToScene();
        } else {
            tabBar.setVisible(true);
            tabBar.setManaged(true);
            dashboardPane.setVisible(true);
            dashboardPane.setManaged(true);
            settingsPane.setVisible(false);
            settingsPane.setManaged(false);
            if (compactWidget != null) {
                compactWidget.setVisible(false);
                compactWidget.setManaged(false);
            }
            titleBar.setVisible(true);
            titleBar.setManaged(true);
            statusLabel.setVisible(true);
            statusLabel.setManaged(true);
            rootPane.setPadding(new Insets(8));
            stage.setWidth(320);
            stage.setHeight(220);
        }
        moveToBottomRight();
    }

    private void showDashboard() {
        dashboardPane.setVisible(true);
        dashboardPane.setManaged(true);
        settingsPane.setVisible(false);
        settingsPane.setManaged(false);
        if (compactWidget != null) {
            compactWidget.setVisible(false);
            compactWidget.setManaged(false);
        }
    }

    private void showSettings() {
        if (compactModeCheck.isSelected()) {
            compactModeCheck.setSelected(false);
            applyCompactMode();
        }
        dashboardPane.setVisible(false);
        dashboardPane.setManaged(false);
        settingsPane.setVisible(true);
        settingsPane.setManaged(true);
    }

    private void installCompactWidgetInteractions(VBox node) {
        node.setOnMousePressed(e -> {
            dragOffsetX = e.getSceneX();
            dragOffsetY = e.getSceneY();
        });
        node.setOnMouseDragged(e -> {
            if (compactModeCheck != null && compactModeCheck.isSelected()) {
                stage.setX(e.getScreenX() - dragOffsetX);
                stage.setY(e.getScreenY() - dragOffsetY);
            }
        });
        node.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                compactModeCheck.setSelected(false);
                applyCompactMode();
                saveConfig();
                showWindowFromTray();
            }
        });
    }


    private void updateLunchInputState() {
        boolean enabled = lunchBreakEnabledCheck.isSelected();
        lunchStartField.setDisable(!enabled);
        lunchEndField.setDisable(!enabled);
    }

    private void moveToBottomRight() {
        var vb = Screen.getPrimary().getVisualBounds();
        stage.setX(vb.getMaxX() - stage.getWidth() - 12);
        stage.setY(vb.getMaxY() - stage.getHeight() - 12);
    }

    private Label metricLabel(String title, String value) {
        Label l = new Label(title + "：" + value);
        l.setStyle("-fx-text-fill: #e5e7eb; -fx-font-size: 15px; -fx-font-weight: 700;");
        return l;
    }

    private Label rowLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill: #cbd5e1;");
        return l;
    }

    private void styleActionButton(Button button) {
        button.setStyle("-fx-background-color:#2563eb;-fx-text-fill:white;-fx-background-radius:10;-fx-font-weight:600;");
    }

    private void styleHeaderBtn(Button button) {
        button.setStyle("-fx-background-color:transparent;-fx-text-fill:#cbd5e1;-fx-font-weight:700;");
    }

    private void styleCompactHeaderBtn(Button button) {
        button.setStyle("-fx-background-color: rgba(37,99,235,0.18); -fx-text-fill: #ffffff; -fx-font-weight: 800; -fx-background-radius: 8; -fx-border-color: rgba(255,255,255,0.18); -fx-border-radius: 8;");
    }

    private BigDecimal parseDecimal(String text, BigDecimal fallback) {
        try { return new BigDecimal(text.trim()); } catch (Exception e) { return fallback; }
    }

    private LocalTime parseTime(String text, LocalTime fallback) {
        try { return LocalTime.parse(text.trim()); } catch (Exception e) { return fallback; }
    }

    private String fmt(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private void setStatus(String text) {
        if (statusLabel != null) statusLabel.setText(text);
    }
}
