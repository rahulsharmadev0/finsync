Compiled successfully. The fix adds `@ConstructorProperties` annotation which tells Spring the exact parameter names without needing to read them from bytecode. This avoids the ASM incompatibility issue with Java 21.

**Summary of fix:**

| Issue                                          | Cause                                                           | Fix                                                                                 |
| ---------------------------------------------- | --------------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| `ArrayIndexOutOfBoundsException` in Spring ASM | Old Spring ASM can't parse Java 21 bytecode for parameter names | Added `@ConstructorProperties({"gatewayGrpcClient", "terminalContext"})` annotation |
