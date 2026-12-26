/*
 * Copyright (c) 2013, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */
#include <android/log.h>
#include <dlfcn.h>
#include <errno.h>
#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <pthread.h>
#include <stdarg.h>
#include <unistd.h>
// Boardwalk: missing include
#include <string.h>

#include "logger/logger.h"
#include "utils.h"
#include "environ/environ.h"

// Uncomment to try redirect signal handling to JVM
// #define TRY_SIG2JVM

// PojavLancher: fixme: are these wrong?
#define FULL_VERSION "1.8.0-internal"
#define DOT_VERSION "1.8"

static const char* const_progname = "java";
static const char* const_launcher = "openjdk";
static const char** const_jargs = NULL;
static const char** const_appclasspath = NULL;
static const jboolean const_javaw = JNI_FALSE;
static const jboolean const_cpwildcard = JNI_TRUE;
static const jint const_ergo_class = 0; // DEFAULT_POLICY

typedef jint JLI_Launch_func(int argc, char ** argv, /* main argc, argc */
        int jargc, const char** jargv,          /* java args */
        int appclassc, const char** appclassv,  /* app classpath */
        const char* fullversion,                /* full version defined */
        const char* dotversion,                 /* dot version defined */
        const char* pname,                      /* program name */
        const char* lname,                      /* launcher name */
        jboolean javaargs,                      /* JAVA_ARGS */
        jboolean cpwildcard,                    /* classpath wildcard*/
        jboolean javaw,                         /* windows-only javaw */
        jint ergo                               /* ergonomics class policy */
);

struct {
    sigset_t tracked_sigset;
    int pipe[2];
} abort_waiter_data;

_Noreturn extern void nominal_exit(int code, bool is_signal);

_Noreturn static void* abort_waiter_thread(void* extraArg) {
    pthread_sigmask(SIG_BLOCK, &abort_waiter_data.tracked_sigset, NULL);
    int signal;
    read(abort_waiter_data.pipe[0], &signal, sizeof(int));
    nominal_exit(signal, true);
}

_Noreturn static void abort_waiter_handler(int signal) {
    write(abort_waiter_data.pipe[1], &signal, sizeof(int));
    while(1) {}
}

static char s_last_error[1024] = {0};
static int s_abort_waiter_initialized = 0;

static void set_last_error(const char* fmt, ...) {
    va_list args;
    va_start(args, fmt);
    vsnprintf(s_last_error, sizeof(s_last_error), fmt, args);
    va_end(args);
    LOG_TO_E("%s", s_last_error);
}

static void abort_waiter_setup() {
    if (s_abort_waiter_initialized) return;

    const static int tracked_signals[] = {SIGABRT};
    const static int ntracked = (sizeof(tracked_signals) / sizeof(tracked_signals[0]));
    struct sigaction sigactions[ntracked];
    memset(sigactions, 0, sizeof(sigactions));
    sigemptyset(&abort_waiter_data.tracked_sigset);

    for (size_t i = 0; i < ntracked; i++)
    {
        sigaddset(&abort_waiter_data.tracked_sigset, tracked_signals[i]);
        sigactions[i].sa_handler = abort_waiter_handler;
    }

    if (pipe(abort_waiter_data.pipe) != 0)
    {
        LOG_TO_E("Failed to set up aborter pipe: %s", strerror(errno));
        return;
    }

    pthread_t waiter_thread; int result;

    if ((result = pthread_create(&waiter_thread, NULL, abort_waiter_thread, NULL)) != 0)
    {
        LOG_TO_E("Failed to start up waiter thread: %s", strerror(result));
        for(int i = 0; i < 2; i++) close(abort_waiter_data.pipe[i]);
        return;
    }
    pthread_detach(waiter_thread);

    for (size_t i = 0; i < ntracked; i++)
    {
        if (sigaction(tracked_signals[i], &sigactions[i], NULL) != 0)
        {
            LOG_TO_E("Failed to set signal handler for signal %zu: %s", i, strerror(errno));
        }
    }
    s_abort_waiter_initialized = 1;
}

static const char* safe_dlerror(void) {
    const char* err = dlerror();
    return (err != NULL && err[0] != '\0') ? err : "unknown dlopen error";
}

static jint launchJVM(int margc, char** margv) {
   s_last_error[0] = '\0';

   const char* java_home = getenv("JAVA_HOME");
   const char* ld_path = getenv("LD_LIBRARY_PATH");
   char cwd_buf[1024] = {0};
   if (getcwd(cwd_buf, sizeof(cwd_buf)) == NULL) {
       snprintf(cwd_buf, sizeof(cwd_buf), "<unknown: %s>", strerror(errno));
   }
   LOG_TO_I("[jre_launcher] cwd=%s", cwd_buf);
   LOG_TO_I("[jre_launcher] JAVA_HOME=%s", java_home ? java_home : "<null>");
   LOG_TO_I("[jre_launcher] LD_LIBRARY_PATH=%s", ld_path ? ld_path : "<null>");

   // Clear stale dlerror and attempt direct name resolution first
   dlerror();
   void* libjli = dlopen("libjli.so", RTLD_LAZY | RTLD_GLOBAL);
   char direct_err[512] = {0};
   char fallback_err[512] = {0};
   char loaded_jli_path[1024] = {0};
   int found_jli_file = 0;

   if (libjli != NULL) {
       snprintf(loaded_jli_path, sizeof(loaded_jli_path), "libjli.so (linker search path)");
       LOG_TO_I("[jre_launcher] Loaded %s", loaded_jli_path);
   } else {
       snprintf(direct_err, sizeof(direct_err), "%s", safe_dlerror());
       LOG_TO_W("[jre_launcher] dlopen(\"libjli.so\") failed: %s", direct_err);

       if (java_home != NULL && java_home[0] != '\0') {
           char path[1024];
           const char* subpaths[] = {
               "/lib/jli/libjli.so",
               "/lib/libjli.so",
               "/lib/aarch64/jli/libjli.so",
               "/lib/aarch32/jli/libjli.so",
               "/lib/arm/jli/libjli.so",
               "/lib/i386/jli/libjli.so",
               "/lib/amd64/jli/libjli.so",
               "/lib/x86_64/jli/libjli.so",
               "/jre/lib/aarch64/jli/libjli.so",
               "/jre/lib/aarch32/jli/libjli.so",
               "/jre/lib/arm/jli/libjli.so",
               "/jre/lib/amd64/jli/libjli.so",
               "/jre/lib/x86_64/jli/libjli.so",
               "/jre/lib/jli/libjli.so",
               "/jre/lib/libjli.so"
           };
           for (size_t i = 0; i < sizeof(subpaths)/sizeof(subpaths[0]); i++) {
               snprintf(path, sizeof(path), "%s%s", java_home, subpaths[i]);
               if (access(path, F_OK) != 0) {
                   continue;
               }
               found_jli_file = 1;
               LOG_TO_I("[jre_launcher] Found candidate libjli at %s (readable=%d)", path, access(path, R_OK) == 0 ? 1 : 0);
               dlerror();
               libjli = dlopen(path, RTLD_LAZY | RTLD_GLOBAL);
               if (libjli != NULL) {
                   snprintf(loaded_jli_path, sizeof(loaded_jli_path), "%s", path);
                   LOG_TO_I("[jre_launcher] Loaded libjli from fallback path: %s", path);
                   break;
               } else {
                   const char* err = safe_dlerror();
                   LOG_TO_E("[jre_launcher] dlopen(%s) failed: %s", path, err);
                   if (fallback_err[0] == '\0') {
                       snprintf(fallback_err, sizeof(fallback_err), "%s -> %s", path, err);
                   }
               }
           }
       }
   }

   if (NULL == libjli)
   {
       if (fallback_err[0] != '\0') {
           set_last_error("Failed to load libjli.so: %s", fallback_err);
       } else if (!found_jli_file) {
           set_last_error("libjli.so not found under JAVA_HOME=%s (direct dlopen: %s)",
                          java_home ? java_home : "<null>",
                          direct_err[0] ? direct_err : "none");
       } else {
           set_last_error("Failed to load libjli.so: %s", direct_err[0] ? direct_err : safe_dlerror());
       }
       return -1;
   }

   dlerror();
   JLI_Launch_func *pJLI_Launch = (JLI_Launch_func *)dlsym(libjli, "JLI_Launch");
   if (NULL == pJLI_Launch)
   {
       const char* sym_err = safe_dlerror();
       set_last_error("dlsym(JLI_Launch) failed in %s: %s", loaded_jli_path, sym_err);
       return -1;
   }

   // Optional pre-check for libjvm.so diagnostics (JLI loads it internally too)
   if (java_home != NULL && java_home[0] != '\0') {
       const char* jvm_subpaths[] = {
           "/lib/server/libjvm.so",
           "/lib/aarch64/server/libjvm.so",
           "/lib/arm/server/libjvm.so",
           "/lib/x86_64/server/libjvm.so",
           "/lib/amd64/server/libjvm.so",
           "/lib/i386/server/libjvm.so",
           "/jre/lib/aarch64/server/libjvm.so",
           "/jre/lib/server/libjvm.so"
       };
       char jvm_path[1024];
       for (size_t i = 0; i < sizeof(jvm_subpaths)/sizeof(jvm_subpaths[0]); i++) {
           snprintf(jvm_path, sizeof(jvm_path), "%s%s", java_home, jvm_subpaths[i]);
           if (access(jvm_path, F_OK) == 0) {
               dlerror();
               void* libjvm = dlopen(jvm_path, RTLD_LAZY | RTLD_GLOBAL);
               if (libjvm == NULL) {
                   const char* jerr = safe_dlerror();
                   set_last_error("Failed to preload libjvm.so (%s): %s", jvm_path, jerr);
                   return -1;
               }
               LOG_TO_I("[jre_launcher] Preloaded libjvm.so: %s", jvm_path);
               break;
           }
       }
   }

   struct sigaction clean_sa;
   memset(&clean_sa, 0, sizeof (struct sigaction));

   for (int sigid = SIGHUP; sigid < NSIG; sigid++)
   {
       if (sigid == SIGSEGV)
           clean_sa.sa_handler = SIG_IGN;
       else clean_sa.sa_handler = SIG_DFL;

       sigaction(sigid, &clean_sa, NULL);
   }

   abort_waiter_setup();

   LOG_TO_I("[jre_launcher] Calling JLI_Launch (argc=%d) via %s", margc, loaded_jli_path);

   jint exit_code = pJLI_Launch(margc, margv,
                   0, NULL, // sizeof(const_jargs) / sizeof(char *), const_jargs,
                   0, NULL, // sizeof(const_appclasspath) / sizeof(char *), const_appclasspath,
                   FULL_VERSION,
                   DOT_VERSION,
                   (const_progname != NULL) ? const_progname : *margv,
                   (const_launcher != NULL) ? const_launcher : *margv,
                   (const_jargs != NULL) ? JNI_TRUE : JNI_FALSE,
                   const_cpwildcard, const_javaw, const_ergo_class);

   if (exit_code != 0 && s_last_error[0] == '\0') {
       set_last_error("JLI_Launch returned exit code %d. Check console stderr output above for JVM details.", exit_code);
   }
   return exit_code;
}

JNIEXPORT jstring JNICALL Java_com_oracle_dalvik_VMLauncher_getLastError(JNIEnv *env, jclass clazz) {
    if (s_last_error[0] == '\0') {
        return NULL;
    }
    return (*env)->NewStringUTF(env, s_last_error);
}

JNIEXPORT jint JNICALL Java_com_oracle_dalvik_VMLauncher_launchJVM(JNIEnv *env, jclass clazz, jobjectArray argsArray) {
    jint res = 0;

    // Save dalvik JNIEnv pointer for JVM launch thread
    pojav_environ->dalvikJNIEnvPtr_ANDROID = env;

    if (argsArray == NULL)
    {
        set_last_error("VMLauncher.launchJVM received null args array");
        return -1;
    }

    int argc = (*env)->GetArrayLength(env, argsArray);
    char **argv = convert_to_char_array(env, argsArray);
    LOG_TO_D("Done processing args (argc=%d)", argc);

    res = launchJVM(argc, argv);

    LOG_TO_D("Going to free args");
    free_char_array(env, argsArray, (const char **)argv);

    LOG_TO_D("Free done (exit=%d)", res);
    return res;
}
