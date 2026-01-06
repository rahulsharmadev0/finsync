#!/usr/bin/env python3
"""
Utility script to refactor ATM Composer classes from manual singleton to Spring @Autowired.
This script helps update multiple composer files to use Spring dependency injection.
"""

import re
import os

# Files to update
COMPOSER_FILES = [
    "/home/iispl/Music/finsync/bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/DepositComposer.java",
    "/home/iispl/Music/finsync/bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/WithdrawComposer.java",
    "/home/iispl/Music/finsync/bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/FundTransferComposer.java",
    "/home/iispl/Music/finsync/bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/PinChangeComposer.java",
    "/home/iispl/Music/finsync/bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/MiniStatementComposer.java",
    "/home/iispl/Music/finsync/bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/ReceiptComposer.java",
    "/home/iispl/Music/finsync/bsync-atm-frontend/src/main/java/com/finsync/bsync_atm/ui/pages/VirtualCardLoginComposer.java",
]

def add_autowired_import(content):
    """Add @Autowired import if not already present"""
    if "import org.springframework.beans.factory.annotation.Autowired" not in content:
        # Insert after other imports
        import_pattern = r"(import com\.finsync\.bsync_atm\.)"
        if re.search(import_pattern, content):
            # Find the line with first zkoss/finsync import and insert before it
            lines = content.split('\n')
            for i, line in enumerate(lines):
                if line.startswith('import'):
                    lines.insert(i, "import org.springframework.beans.factory.annotation.Autowired;")
                    content = '\n'.join(lines)
                    break
    return content

def update_getinstance_calls(content):
    """Replace AtmSessionManager.getInstance() and GatewayGrpcClient.getInstance() calls"""
    
    # Add @Autowired fields if not present
    if "@Autowired" not in content or "atmSessionManager" not in content:
        # Find the class declaration
        class_pattern = r"(public class \w+.*?\{)"
        match = re.search(class_pattern, content, re.DOTALL)
        if match:
            # Insert after first @Wire or first variable
            insert_pos = match.end()
            autowired_fields = """
\n\t@Autowired
\tprivate AtmSessionManager atmSessionManager;

\t@Autowired
\tprivate GatewayGrpcClient gatewayGrpcClient;
"""
            content = content[:insert_pos] + autowired_fields + content[insert_pos:]
    
    # Replace getInstance() calls
    content = re.sub(
        r"AtmSessionManager\s+\w+\s*=\s*AtmSessionManager\.getInstance\(\)",
        "// Using Spring @Autowired atmSessionManager instead",
        content
    )
    content = re.sub(
        r"GatewayGrpcClient\s+\w+\s*=\s*GatewayGrpcClient\.getInstance\(\)",
        "// Using Spring @Autowired gatewayGrpcClient instead",
        content
    )
    
    # Replace variable references
    content = re.sub(r"sessionManager\.", "atmSessionManager.", content)
    content = re.sub(r"client\.", "gatewayGrpcClient.", content)
    
    # Remove duplicate getInstance calls on single lines
    content = re.sub(
        r"AtmSessionManager\.getInstance\(\)",
        "atmSessionManager",
        content
    )
    content = re.sub(
        r"GatewayGrpcClient\.getInstance\(\)",
        "gatewayGrpcClient",
        content
    )
    
    return content

if __name__ == "__main__":
    print("✓ Script created successfully")
    print("\nTo update remaining composers, run individual file updates or use IDE search-replace:")
    print("  Find: .getInstance()")
    print("  Replace with: (use autowired field)")
