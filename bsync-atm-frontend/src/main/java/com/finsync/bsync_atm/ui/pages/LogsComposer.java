package com.finsync.bsync_atm.ui.pages;

import com.finsync.bsync_atm.domain.dao.LogsDao;
import com.finsync.bsync_atm.domain.model.LogEntry;
import com.finsync.bsync_atm.domain.model.LogEntry.LogCategory;
import com.finsync.bsync_atm.domain.model.LogEntry.Severity;
import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import lombok.extern.slf4j.Slf4j;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;
import org.zkoss.zul.*;

import java.util.List;

/**
 * Composer for Transaction Logs page.
 * Displays unified logs from multiple sources:
 * - Cassette transactions (withdrawals, deposits, replenishments)
 * - Low cash alerts
 * - Inventory updates
 */
@Slf4j
@VariableResolver(DelegatingVariableResolver.class)
public class LogsComposer extends SelectorComposer<Window> {
    private static final long serialVersionUID = 1L;
    
    private static final int DEFAULT_PAGE_SIZE = 100;

    // ========== Header Components ==========
    @Wire
    private Label atmIdLabel;
    
    // ========== Filter Buttons ==========
    @Wire
    private Button btnAll;
    
    @Wire
    private Button btnTransactions;
    
    @Wire
    private Button btnCashMgmt;
    
    @Wire
    private Button btnAlerts;
    
    @Wire
    private Button btnRefresh;

    // ========== Grid Components ==========
    @Wire
    private Rows logRows;

    // ========== Footer ==========
    @Wire
    private Label footerLabel;

    // ========== Spring Beans ==========
    @WireVariable
    private IAtmSessionManager atmSessionManager;

    @WireVariable
    private LogsDao logsDao;

    // State
    private String atmId;
    private LogCategory currentFilter = null; // null = ALL
    private int totalLogs = 0;

    @Override
    public void doAfterCompose(Window comp) throws Exception {
        super.doAfterCompose(comp);

        // Guard: redirect if not bound
        if (atmSessionManager == null || !atmSessionManager.isAtmBound()) {
            log.warn("ATM not bound, redirecting to selection page");
            Executions.sendRedirect("/secure/atm-selection.zul");
            return;
        }

        atmId = atmSessionManager.getBoundAtmId();
        atmIdLabel.setValue("ATM ID: " + atmId);

        // Load initial data (all logs)
        loadLogs();
        
        // Set initial button state
        setActiveButton(btnAll);
    }

    /**
     * Load logs based on current filter
     */
    private void loadLogs() {
        log.info("Loading logs for ATM: {}, filter: {}", atmId, currentFilter);
        
        logRows.getChildren().clear();
        
        List<LogEntry> logs;
        if (currentFilter == null) {
            logs = logsDao.findAllByAtmId(atmId, DEFAULT_PAGE_SIZE);
            totalLogs = logsDao.countByAtmId(atmId);
        } else {
            logs = logsDao.findByAtmIdAndCategory(atmId, currentFilter, DEFAULT_PAGE_SIZE);
            totalLogs = logs.size();
        }
        
        if (logs.isEmpty()) {
            // Show empty state
            Row emptyRow = new Row();
            emptyRow.appendChild(new Label(""));
            emptyRow.appendChild(new Label(""));
            Label emptyLabel = new Label("No log entries found");
            emptyLabel.setSclass("text-grey");
            emptyRow.appendChild(emptyLabel);
            emptyRow.appendChild(new Label(""));
            logRows.appendChild(emptyRow);
        } else {
            for (LogEntry entry : logs) {
                Row row = createLogRow(entry);
                logRows.appendChild(row);
            }
        }
        
        // Update footer
        footerLabel.setValue(String.format("Showing %d of %d log entries", logs.size(), totalLogs));
        
        log.info("Loaded {} log entries", logs.size());
    }

    /**
     * Create a row for a log entry
     */
    private Row createLogRow(LogEntry entry) {
        Row row = new Row();
        
        // Timestamp column (date + time)
        Vlayout timestampLayout = new Vlayout();
        timestampLayout.setSpacing("2px");
        Label dateLabel = new Label(entry.getFormattedDate());
        Label timeLabel = new Label(entry.getFormattedTime());
        timeLabel.setSclass("text-grey");
        timestampLayout.appendChild(dateLabel);
        timestampLayout.appendChild(timeLabel);
        row.appendChild(timestampLayout);
        
        // Type column (icon + badge)
        Hlayout typeLayout = new Hlayout();
        typeLayout.setSpacing("8px");
        typeLayout.setValign("middle");
        Label iconLabel = new Label(entry.getTypeIcon());
        iconLabel.setSclass("type-icon");
        Label badgeLabel = new Label(entry.getBadgeText());
        badgeLabel.setSclass("txn-badge " + getBadgeClass(entry));
        typeLayout.appendChild(iconLabel);
        typeLayout.appendChild(badgeLabel);
        row.appendChild(typeLayout);
        
        // Description column
        Label descLabel = new Label(entry.getDescription());
        descLabel.setMaxlength(100);
        descLabel.setTooltiptext(entry.getDescription());
        row.appendChild(descLabel);
        
        // Severity column
        Severity severity = entry.getSeverity();
        Label severityLabel = new Label(severity.getIcon());
        severityLabel.setSclass("severity-icon " + severity.getCssClass());
        severityLabel.setTooltiptext(severity.name());
        row.appendChild(severityLabel);
        
        return row;
    }
    
    /**
     * Get CSS class for badge based on log type
     */
    private String getBadgeClass(LogEntry entry) {
        return switch (entry.getType()) {
            case WITHDRAWAL -> "badge-withdrawal";
            case DEPOSIT -> "badge-deposit";
            case BALANCE_INQUIRY, MINI_STATEMENT -> "badge-inquiry";
            case REPLENISH -> "badge-replenish";
            case MANUAL_ADJUSTMENT -> "badge-adjustment";
            case LOW_CASH_ALERT -> "badge-alert";
            case ALERT_RESOLVED -> "badge-resolved";
            case ALERT_ACKNOWLEDGED -> "badge-acknowledged";
            default -> "badge-default";
        };
    }

    /**
     * Set active button styling
     */
    private void setActiveButton(Button activeBtn) {
        // Remove active class from all buttons
        btnAll.setSclass("log-btn");
        btnTransactions.setSclass("log-btn");
        btnCashMgmt.setSclass("log-btn");
        btnAlerts.setSclass("log-btn");
        
        // Add active class to selected button
        activeBtn.setSclass("log-btn log-btn-active");
    }

    // ========== Event Listeners ==========

    @Listen("onClick = #btnAll")
    public void onFilterAll() {
        currentFilter = null;
        setActiveButton(btnAll);
        loadLogs();
    }

    @Listen("onClick = #btnTransactions")
    public void onFilterTransactions() {
        currentFilter = LogCategory.TRANSACTION;
        setActiveButton(btnTransactions);
        loadLogs();
    }

    @Listen("onClick = #btnCashMgmt")
    public void onFilterCashManagement() {
        currentFilter = LogCategory.CASH_MANAGEMENT;
        setActiveButton(btnCashMgmt);
        loadLogs();
    }

    @Listen("onClick = #btnAlerts")
    public void onFilterAlerts() {
        currentFilter = LogCategory.ALERT;
        setActiveButton(btnAlerts);
        loadLogs();
    }

    @Listen("onClick = #btnRefresh")
    public void onRefresh() {
        loadLogs();
    }
}
