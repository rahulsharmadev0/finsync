package com.finsync.bsync_atm.ui.pages;

import com.finsync.bsync_atm.domain.model.AtmCassette;
import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.ICashInventoryManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;
import org.zkoss.zul.*;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/**
 * Composer for Cash Inventory Management page.
 * Allows engineers to manage ATM cassettes:
 * - Fill cassettes to max capacity
 * - Update minimum thresholds
 * - Enable/disable cassettes
 * - Add new cassettes
 * - Delete empty cassettes
 */
@Slf4j
@VariableResolver(DelegatingVariableResolver.class)
public class CashInventoryComposer extends SelectorComposer<Window> {
    private static final long serialVersionUID = 1L;

    // ========== Page Components ==========
    @Wire
    private Label atmIdLabel;

    @Wire
    private Label engineerNameLabel;

    @Wire
    private Rows cassetteRows;

    // ========== Add New Cassette Form ==========
    @Wire
    private Intbox newDenomination;

    @Wire
    private Intbox newMaxCapacity;

    @Wire
    private Intbox newMinThreshold;

    @Wire
    private Checkbox newIsActive;

    // ========== Summary Labels ==========
    @Wire
    private Label totalValueLabel;

    @Wire
    private Label totalNotesLabel;

    @Wire
    private Label activeCassettesLabel;

    @Wire
    private Label lowCashAlertsLabel;

    // ========== Spring Beans ==========
    @WireVariable
    private IAtmSessionManager atmSessionManager;

    @WireVariable
    private ICashInventoryManager cashInventoryManager;

    private String currentEngineerId;
    private final NumberFormat currencyFormat = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));

    @Override
    public void doAfterCompose(Window comp) throws Exception {
        super.doAfterCompose(comp);

        // Guard: redirect if not bound
        if (atmSessionManager == null || !atmSessionManager.isAtmBound()) {
            log.warn("ATM not bound, redirecting to selection page");
            Executions.sendRedirect("/secure/atm-selection.zul");
            return;
        }

        // Get current engineer
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        currentEngineerId = auth != null ? auth.getName() : "unknown";
        engineerNameLabel.setValue(currentEngineerId);

        // Set ATM ID
        atmIdLabel.setValue("ATM ID: " + atmSessionManager.getBoundAtmId());

        // Initialize CashInventoryManager if not already initialized
        if (cashInventoryManager != null) {
            cashInventoryManager.initialize();
        }

        // Load data
        loadCassetteGrid();
        updateSummary();
    }

    /**
     * Load all cassettes into the grid
     */
    private void loadCassetteGrid() {
        cassetteRows.getChildren().clear();

        List<AtmCassette> cassettes = cashInventoryManager.getAllCassettesForManagement();

        for (AtmCassette cassette : cassettes) {
            Row row = createCassetteRow(cassette);
            cassetteRows.appendChild(row);
        }

        log.info("Loaded {} cassettes into grid", cassettes.size());
    }

    /**
     * Create a grid row for a cassette
     */
    private Row createCassetteRow(AtmCassette cassette) {
        Row row = new Row();
        row.setAttribute("cassetteId", cassette.getId());

        // Slot Number
        Label slotLabel = new Label(String.valueOf(cassette.getSlotNumber()));
        slotLabel.setSclass("slot-label");
        row.appendChild(slotLabel);

        // Denomination
        Label denomLabel = new Label("₹" + cassette.getDenomination());
        denomLabel.setSclass("denom-label");
        row.appendChild(denomLabel);

        // Note Count
        Label countLabel = new Label(String.valueOf(cassette.getNoteCount()));
        countLabel.setSclass(cassette.isLowCash() ? "count-label low-cash" : "count-label");
        row.appendChild(countLabel);

        // Max Capacity
        Label capacityLabel = new Label(String.valueOf(cassette.getMaxCapacity()));
        row.appendChild(capacityLabel);

        // Fill Level Progress Bar
        Div fillContainer = new Div();
        fillContainer.setSclass("fill-level-container");
        
        double fillPercentage = cassette.getMaxCapacity() > 0 
            ? (cassette.getNoteCount() * 100.0 / cassette.getMaxCapacity()) : 0;
        
        Div progressBar = new Div();
        progressBar.setSclass("mini-progress-bar");
        
        Div progressFill = new Div();
        progressFill.setSclass(getFillClass(fillPercentage));
        progressFill.setStyle("width: " + fillPercentage + "%;");
        progressBar.appendChild(progressFill);
        
        Label percentLabel = new Label(String.format("%.0f%%", fillPercentage));
        percentLabel.setSclass("fill-percent");
        
        fillContainer.appendChild(progressBar);
        fillContainer.appendChild(percentLabel);
        row.appendChild(fillContainer);

        // Min Threshold (editable)
        Hlayout thresholdLayout = new Hlayout();
        thresholdLayout.setValign("middle");
        thresholdLayout.setSpacing("5px");
        
        Intbox thresholdInput = new Intbox(cassette.getMinThreshold());
        thresholdInput.setWidth("70px");
        thresholdInput.setSclass("threshold-input");
        
        Button saveThresholdBtn = new Button("✓");
        saveThresholdBtn.setSclass("save-threshold-btn");
        saveThresholdBtn.addEventListener(Events.ON_CLICK, e -> {
            updateThreshold(cassette.getId(), thresholdInput.getValue());
        });
        
        thresholdLayout.appendChild(thresholdInput);
        thresholdLayout.appendChild(saveThresholdBtn);
        row.appendChild(thresholdLayout);

        // Active Status (toggle)
        Checkbox activeToggle = new Checkbox();
        activeToggle.setMold("switch");
        activeToggle.setChecked(cassette.getIsActive());
        activeToggle.addEventListener(Events.ON_CHECK, e -> {
            toggleCassetteStatus(cassette.getId(), activeToggle.isChecked());
        });
        row.appendChild(activeToggle);

        // Actions (Manage, Delete)
        Hlayout actionsLayout = new Hlayout();
        actionsLayout.setSpacing("8px");
        
        Button manageBtn = new Button("MANAGE");
        manageBtn.setSclass("manage-btn");
        manageBtn.addEventListener(Events.ON_CLICK, e -> {
            showCassetteManageDialog(cassette);
        });
        
        Button deleteBtn = new Button("✕");
        deleteBtn.setSclass("delete-btn");
        deleteBtn.setDisabled(cassette.getNoteCount() > 0);
        deleteBtn.setTooltiptext(cassette.getNoteCount() > 0 ? "Cannot delete: cassette has notes" : "Delete cassette");
        deleteBtn.addEventListener(Events.ON_CLICK, e -> {
            confirmDeleteCassette(cassette.getId(), cassette.getDenomination());
        });
        
        actionsLayout.appendChild(manageBtn);
        actionsLayout.appendChild(deleteBtn);
        row.appendChild(actionsLayout);

        // Style row based on status
        if (!cassette.getIsActive()) {
            row.setSclass("cassette-row disabled-row");
        } else if (cassette.isLowCash()) {
            row.setSclass("cassette-row low-cash-row");
        } else {
            row.setSclass("cassette-row");
        }

        return row;
    }

    /**
     * Get CSS class for fill level
     */
    private String getFillClass(double percentage) {
        if (percentage < 25) {
            return "mini-progress-fill fill-low";
        } else if (percentage < 50) {
            return "mini-progress-fill fill-medium";
        } else {
            return "mini-progress-fill fill-good";
        }
    }

    /**
     * Update summary statistics
     */
    private void updateSummary() {
        List<AtmCassette> cassettes = cashInventoryManager.getAllCassettesForManagement();

        int totalNotes = 0;
        long totalValue = 0;
        int activeCassettes = 0;
        int lowCashCount = 0;

        for (AtmCassette cassette : cassettes) {
            totalNotes += cassette.getNoteCount();
            totalValue += (long) cassette.getNoteCount() * cassette.getDenomination();
            if (cassette.getIsActive()) {
                activeCassettes++;
                if (cassette.isLowCash()) {
                    lowCashCount++;
                }
            }
        }

        totalValueLabel.setValue(currencyFormat.format(totalValue));
        totalNotesLabel.setValue(String.valueOf(totalNotes));
        activeCassettesLabel.setValue(activeCassettes + "/" + cassettes.size());
        lowCashAlertsLabel.setValue(String.valueOf(lowCashCount));
        
        // Style low cash alerts
        if (lowCashCount > 0) {
            lowCashAlertsLabel.setSclass("summary-value-alert alert-active");
        } else {
            lowCashAlertsLabel.setSclass("summary-value-alert");
        }
    }

    // ========== Action Handlers ==========

    /**
     * Show cassette management dialog
     */
    private void showCassetteManageDialog(AtmCassette cassette) {
        // Create modal window
        Window dialog = new Window();
        dialog.setTitle("Manage Cassette - Slot " + cassette.getSlotNumber());
        dialog.setWidth("450px");
        dialog.setClosable(true);
        dialog.setBorder("normal");
        dialog.setSclass("cassette-dialog");

        Vlayout content = new Vlayout();
        content.setSpacing("16px");
        content.setStyle("padding: 20px;");

        // Cassette Info Header
        Div headerDiv = new Div();
        headerDiv.setSclass("dialog-header");
        
        Label titleLabel = new Label("₹" + cassette.getDenomination() + " Cassette");
        titleLabel.setSclass("dialog-title");
        headerDiv.appendChild(titleLabel);
        
        Label slotLabel = new Label("Slot #" + cassette.getSlotNumber());
        slotLabel.setSclass("dialog-subtitle");
        headerDiv.appendChild(slotLabel);
        
        content.appendChild(headerDiv);

        // Current Status
        Div statusDiv = new Div();
        statusDiv.setSclass("dialog-status-section");
        
        // Notes info
        Hlayout notesRow = new Hlayout();
        notesRow.setValign("middle");
        notesRow.setSclass("dialog-info-row");
        Label notesLabel = new Label("Current Notes:");
        notesLabel.setSclass("dialog-label");
        Label notesValue = new Label(cassette.getNoteCount() + " / " + cassette.getMaxCapacity());
        notesValue.setSclass("dialog-value");
        notesRow.appendChild(notesLabel);
        notesRow.appendChild(notesValue);
        statusDiv.appendChild(notesRow);
        
        // Fill level
        double fillPercentage = cassette.getMaxCapacity() > 0 
            ? (cassette.getNoteCount() * 100.0 / cassette.getMaxCapacity()) : 0;
        
        Hlayout fillRow = new Hlayout();
        fillRow.setValign("middle");
        fillRow.setSclass("dialog-info-row");
        Label fillLabel = new Label("Fill Level:");
        fillLabel.setSclass("dialog-label");
        Label fillValue = new Label(String.format("%.1f%%", fillPercentage));
        fillValue.setSclass(fillPercentage < 25 ? "dialog-value alert" : "dialog-value");
        fillRow.appendChild(fillLabel);
        fillRow.appendChild(fillValue);
        statusDiv.appendChild(fillRow);
        
        // Cash value
        long cashValue = (long) cassette.getNoteCount() * cassette.getDenomination();
        Hlayout valueRow = new Hlayout();
        valueRow.setValign("middle");
        valueRow.setSclass("dialog-info-row");
        Label valueLabel = new Label("Cash Value:");
        valueLabel.setSclass("dialog-label");
        Label valueAmount = new Label(currencyFormat.format(cashValue));
        valueAmount.setSclass("dialog-value primary");
        valueRow.appendChild(valueLabel);
        valueRow.appendChild(valueAmount);
        statusDiv.appendChild(valueRow);
        
        content.appendChild(statusDiv);

        // Progress bar visualization
        Div progressContainer = new Div();
        progressContainer.setSclass("dialog-progress-container");
        
        Div progressBar = new Div();
        progressBar.setSclass("dialog-progress-bar");
        
        Div progressFill = new Div();
        progressFill.setSclass(getFillClass(fillPercentage).replace("mini-", "dialog-"));
        progressFill.setStyle("width: " + fillPercentage + "%; height: 100%;");
        progressBar.appendChild(progressFill);
        
        progressContainer.appendChild(progressBar);
        content.appendChild(progressContainer);

        // Action Buttons
        Hlayout buttonsLayout = new Hlayout();
        buttonsLayout.setSpacing("12px");
        buttonsLayout.setSclass("dialog-buttons");
        
        // Fill to Max Button
        Button fillBtn = new Button("FILL TO MAX");
        fillBtn.setSclass("dialog-fill-btn");
        fillBtn.setDisabled(cassette.getNoteCount().equals(cassette.getMaxCapacity()));
        fillBtn.addEventListener(Events.ON_CLICK, e -> {
            fillCassetteToMax(cassette.getId());
            dialog.detach();
        });
        
        // Empty Cassette Button
        Button emptyBtn = new Button("EMPTY");
        emptyBtn.setSclass("dialog-empty-btn");
        emptyBtn.setDisabled(cassette.getNoteCount() == 0);
        emptyBtn.addEventListener(Events.ON_CLICK, e -> {
            emptyCassette(cassette.getId());
            dialog.detach();
        });
        
        // Cancel Button
        Button cancelBtn = new Button("CANCEL");
        cancelBtn.setSclass("dialog-cancel-btn");
        cancelBtn.addEventListener(Events.ON_CLICK, e -> dialog.detach());
        
        buttonsLayout.appendChild(fillBtn);
        buttonsLayout.appendChild(emptyBtn);
        buttonsLayout.appendChild(cancelBtn);
        
        content.appendChild(buttonsLayout);

        dialog.appendChild(content);
        
        // Attach to the page and show modal
        dialog.setPage(getSelf().getPage());
        dialog.doModal();
    }

    /**
     * Fill a cassette to its maximum capacity
     */
    private void fillCassetteToMax(Long cassetteId) {
        try {
            cashInventoryManager.fillCassetteToCapacity(cassetteId, currentEngineerId);
            loadCassetteGrid();
            updateSummary();
            Messagebox.show("Cassette filled to maximum capacity.", "Success", 
                Messagebox.OK, Messagebox.INFORMATION);
        } catch (Exception e) {
            log.error("Failed to fill cassette", e);
            Messagebox.show("Error: " + e.getMessage(), "Error", 
                Messagebox.OK, Messagebox.ERROR);
        }
    }

    /**
     * Empty a cassette (set note count to 0)
     */
    private void emptyCassette(Long cassetteId) {
        try {
            cashInventoryManager.emptyCassette(cassetteId, currentEngineerId);
            loadCassetteGrid();
            updateSummary();
            Messagebox.show("Cassette emptied successfully.", "Success", 
                Messagebox.OK, Messagebox.INFORMATION);
        } catch (Exception e) {
            log.error("Failed to empty cassette", e);
            Messagebox.show("Error: " + e.getMessage(), "Error", 
                Messagebox.OK, Messagebox.ERROR);
        }
    }

    /**
     * Update minimum threshold for a cassette
     */
    private void updateThreshold(Long cassetteId, Integer newThreshold) {
        if (newThreshold == null || newThreshold < 0) {
            Messagebox.show("Please enter a valid threshold value.", "Invalid Input", 
                Messagebox.OK, Messagebox.EXCLAMATION);
            return;
        }

        try {
            cashInventoryManager.updateCassetteMinThreshold(cassetteId, newThreshold);
            loadCassetteGrid();
            updateSummary();
            Messagebox.show("Threshold updated successfully.", "Success", 
                Messagebox.OK, Messagebox.INFORMATION);
        } catch (Exception e) {
            log.error("Failed to update threshold", e);
            Messagebox.show("Error: " + e.getMessage(), "Error", 
                Messagebox.OK, Messagebox.ERROR);
        }
    }

    /**
     * Toggle cassette active status
     */
    private void toggleCassetteStatus(Long cassetteId, boolean isActive) {
        try {
            cashInventoryManager.updateCassetteIsActive(cassetteId, isActive);
            loadCassetteGrid();
            updateSummary();
        } catch (Exception e) {
            log.error("Failed to toggle cassette status", e);
            Messagebox.show("Error: " + e.getMessage(), "Error", 
                Messagebox.OK, Messagebox.ERROR);
            loadCassetteGrid(); // Reload to revert UI state
        }
    }

    /**
     * Confirm and delete a cassette
     */
    private void confirmDeleteCassette(Long cassetteId, int denomination) {
        Messagebox.show(
            "Are you sure you want to delete the cassette for ₹" + denomination + "?\n" +
            "This action cannot be undone.",
            "Confirm Delete",
            Messagebox.YES | Messagebox.NO,
            Messagebox.QUESTION,
            event -> {
                if ("onYes".equals(event.getName())) {
                    deleteCassette(cassetteId);
                }
            }
        );
    }

    /**
     * Delete a cassette
     */
    private void deleteCassette(Long cassetteId) {
        try {
            cashInventoryManager.deleteCassette(cassetteId);
            loadCassetteGrid();
            updateSummary();
            Messagebox.show("Cassette deleted successfully.", "Success", 
                Messagebox.OK, Messagebox.INFORMATION);
        } catch (Exception e) {
            log.error("Failed to delete cassette", e);
            Messagebox.show("Error: " + e.getMessage(), "Error", 
                Messagebox.OK, Messagebox.ERROR);
        }
    }

    // ========== Button Listeners ==========

    @Listen("onClick = #addCassetteBtn")
    public void onAddCassette() {
        Integer denom = newDenomination.getValue();
        Integer maxCap = newMaxCapacity.getValue();
        Integer minThresh = newMinThreshold.getValue();
        boolean active = newIsActive.isChecked();

        // Validation
        if (denom == null || denom <= 0) {
            Messagebox.show("Please enter a valid denomination.", "Invalid Input", 
                Messagebox.OK, Messagebox.EXCLAMATION);
            return;
        }
        if (maxCap == null || maxCap <= 0) {
            Messagebox.show("Please enter a valid max capacity.", "Invalid Input", 
                Messagebox.OK, Messagebox.EXCLAMATION);
            return;
        }
        if (minThresh == null || minThresh < 0) {
            Messagebox.show("Please enter a valid min threshold.", "Invalid Input", 
                Messagebox.OK, Messagebox.EXCLAMATION);
            return;
        }
        if (minThresh > maxCap) {
            Messagebox.show("Min threshold cannot exceed max capacity.", "Invalid Input", 
                Messagebox.OK, Messagebox.EXCLAMATION);
            return;
        }

        try {
            cashInventoryManager.addNewCassette(denom, maxCap, minThresh, active);
            
            // Clear form
            newDenomination.setValue(null);
            newMaxCapacity.setValue(2000);
            newMinThreshold.setValue(50);
            newIsActive.setChecked(true);
            
            loadCassetteGrid();
            updateSummary();
            
            Messagebox.show("Cassette added successfully.", "Success", 
                Messagebox.OK, Messagebox.INFORMATION);
        } catch (Exception e) {
            log.error("Failed to add cassette", e);
            Messagebox.show("Error: " + e.getMessage(), "Error", 
                Messagebox.OK, Messagebox.ERROR);
        }
    }

    @Listen("onClick = #refreshBtn")
    public void onRefresh() {
        loadCassetteGrid();
        updateSummary();
    }

    @Listen("onClick = #backBtn")
    public void onBack() {
        Executions.sendRedirect("/secure/dashboard.zul");
    }

    @Listen("onClick = #logoutBtn")
    public void onLogout() {
        try {
            log.info("Engineer logging out");
            SecurityContextHolder.clearContext();
            Executions.sendRedirect("/");
        } catch (Exception e) {
            log.error("Error during logout", e);
            Messagebox.show("Error during logout: " + e.getMessage(), 
                "Error", Messagebox.OK, Messagebox.ERROR);
        }
    }
}
