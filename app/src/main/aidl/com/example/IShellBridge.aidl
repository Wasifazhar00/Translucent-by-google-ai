package com.example;

interface IShellBridge {
    void destroy() = 16777114;

    String getProp(String name) = 1;

    String applyNativeBlur(int level) = 2;

    boolean setAccessibilityComponent(String component, boolean enabled) = 3;

    void watchAndResumeAccessibility(String component, String pausedPkg, String protectedCsv) = 4;

    void cancelWatch() = 5;
}
