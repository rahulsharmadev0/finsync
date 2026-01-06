package com.finsync.bankingsystem.integration.report;

import com.finsync.bankingsystem.integration.context.TestExecutionContext;

/**
 * Test reporter for console output.
 * Formats and displays test results in a readable format.
 */
public class TestReporter {

    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_GREEN = "\u001B[32m";
    private static final String ANSI_RED = "\u001B[31m";
    private static final String ANSI_YELLOW = "\u001B[33m";
    private static final String ANSI_BLUE = "\u001B[34m";
    private static final String ANSI_BOLD = "\u001B[1m";

    public void printHeader() {
        System.out.println("\n" + ANSI_BOLD + ANSI_BLUE +
                "================================================================================");
        System.out.println("           BANKING SYSTEM - INTEGRATION TEST SUITE");
        System.out.println("================================================================================");
        System.out.println("Testing all phases: Onboarding → ATM Operations → Verification → Cleanup");
        System.out.println(
                "================================================================================\n" + ANSI_RESET);
    }

    public void printPhaseHeader(String phaseName) {
        System.out.println("\n" + ANSI_BOLD + ANSI_YELLOW +
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        System.out.println("  " + phaseName);
        System.out.println(
                "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" + ANSI_RESET);
    }

    public void printSuccess(String message) {
        System.out.println(ANSI_GREEN + "✅ " + message + ANSI_RESET);
    }

    public void printError(String message) {
        System.out.println(ANSI_RED + "❌ " + message + ANSI_RESET);
    }

    public void printInfo(String message) {
        System.out.println(ANSI_BLUE + "ℹ️  " + message + ANSI_RESET);
    }

    public void printWarning(String message) {
        System.out.println(ANSI_YELLOW + "⚠️  " + message + ANSI_RESET);
    }

    public void printVerification(String testName, boolean passed, String details) {
        if (passed) {
            System.out.println(ANSI_GREEN + "   🔍 VERIFY [" + testName + "]: PASS - " + details + ANSI_RESET);
        } else {
            System.out.println(ANSI_RED + "   🔍 VERIFY [" + testName + "]: FAIL - " + details + ANSI_RESET);
        }
    }

    public void printSummary(TestExecutionContext context) {
        context.completeTest();

        System.out.println("\n" + ANSI_BOLD + ANSI_BLUE +
                "================================================================================");
        System.out.println("                         TEST EXECUTION SUMMARY");
        System.out.println(
                "================================================================================\n" + ANSI_RESET);

        System.out.println(ANSI_BOLD + "Total Tests:   " + ANSI_RESET + context.getTotalTests());
        System.out.println(ANSI_GREEN + ANSI_BOLD + "Passed:        " + context.getPassedTests() + ANSI_RESET);
        System.out.println(ANSI_RED + ANSI_BOLD + "Failed:        " + context.getFailedTests() + ANSI_RESET);
        System.out.println(ANSI_BLUE + "Duration:      " + context.getTestDurationFormatted() + ANSI_RESET);

        double successRate = (context.getTotalTests() > 0)
                ? ((double) context.getPassedTests() / context.getTotalTests()) * 100
                : 0;
        System.out.println(ANSI_YELLOW + "Success Rate:  " + String.format("%.2f%%", successRate) + ANSI_RESET);

        if (!context.getErrors().isEmpty()) {
            System.out.println("\n" + ANSI_RED + ANSI_BOLD + "ERRORS:\n" + ANSI_RESET);
            for (int i = 0; i < context.getErrors().size(); i++) {
                System.out.println(ANSI_RED + (i + 1) + ". " + context.getErrors().get(i) + ANSI_RESET);
            }
        }

        if (context.getFailedTests() == 0) {
            System.out.println("\n" + ANSI_GREEN + ANSI_BOLD +
                    "🎉 ALL TESTS PASSED! The banking system is working correctly." + ANSI_RESET);
        } else {
            System.out.println("\n" + ANSI_RED + ANSI_BOLD +
                    "⚠️  SOME TESTS FAILED. Please review the errors above." + ANSI_RESET);
        }

        System.out.println("\n" + ANSI_BLUE +
                "================================================================================\n" + ANSI_RESET);
    }
}
