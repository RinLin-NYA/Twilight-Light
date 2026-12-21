/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.core.logging

/**
 * Installs an idempotent platform-level uncaught exception handler that records a FATAL entry
 * and synchronously flushes persisted logs before delegating to any previously installed handler.
 */
expect fun installPlatformCrashHandler()
