//
// Created by movte on 2025/4/25.
//

#include <android/log.h>
#include <stdarg.h>
#include <stdio.h>
#include <string.h>

void zl_log(const char *level, const char *fmt, ...) {
    va_list args;
    char buffer[1024];
    va_start(args, fmt);
    vsnprintf(buffer, sizeof(buffer), fmt, args);
    va_end(args);

    int prio = ANDROID_LOG_INFO;
    if (level != NULL) {
        if (strcmp(level, "ERROR") == 0) prio = ANDROID_LOG_ERROR;
        else if (strcmp(level, "WARN") == 0) prio = ANDROID_LOG_WARN;
        else if (strcmp(level, "DEBUG") == 0) prio = ANDROID_LOG_DEBUG;
    }
    __android_log_print(prio, "CubiqNative", "[%s] %s", level ? level : "INFO", buffer);
    fprintf(stderr, "[%s] %s\n", level ? level : "INFO", buffer);
}