#!/system/bin/sh
#
# Copyright (C) 2026 kimal
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

MODDIR=${0%/*}
[ -d "$MODDIR" ] || MODDIR="/data/adb/modules/luminatweaks"

CONFIG_DIR="/data/adb/.config/lumina"
WATCHDOG_PID_FILE="/data/local/tmp/lumina_watchdog.pid"
STOP_FLAG="$CONFIG_DIR/daemon.disabled"
HEARTBEAT_FILE="$CONFIG_DIR/luminad.alive"

until [ "$(getprop sys.boot_completed)" = "1" ]; do
    sleep 2
done

sleep 3

mkdir -p "$CONFIG_DIR"

isolate_bg_pid() {
    target_pid="$1"
    [ -n "$target_pid" ] || return 0
    for cg in \
        /dev/cpuset/background/cgroup.procs \
        /sys/fs/cgroup/background/cgroup.procs \
        /sys/fs/cgroup/cpuset/background/cgroup.procs \
        /dev/cpuset/background/tasks; do
        if [ -w "$cg" ]; then
            echo "$target_pid" > "$cg" 2>/dev/null && return 0
        fi
    done
    return 0
}

cmd appops set com.luminatweaks POST_NOTIFICATION allow >/dev/null 2>&1
cmd appops set com.luminatweaks RUN_IN_BACKGROUND allow >/dev/null 2>&1
cmd appops set com.luminatweaks RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
cmd appops set com.luminatweaks START_FOREGROUND allow >/dev/null 2>&1
cmd appops set com.luminatweaks SYSTEM_ALERT_WINDOW allow >/dev/null 2>&1
# HyperOS / MIUI vendor numeric ops: AutoStart (10008, 10053), BG pop-up/FGS (10021, 10022, 10026)
for op in 10008 10053 10021 10022 10026; do
    cmd appops set com.luminatweaks "$op" allow >/dev/null 2>&1
done
pm grant com.luminatweaks android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
am set-standby-bucket com.luminatweaks active >/dev/null 2>&1
dumpsys deviceidle whitelist +com.luminatweaks >/dev/null 2>&1

# HyperOS China ROM Millet/PowerKeeper freezer exemption (append safely, never wipe existing list)
if [ -n "$(getprop ro.miui.ui.version.name 2>/dev/null)" ]; then
    ensure_hyperos_csv() {
        key="$1"
        allow_create="$2"
        pkg="com.luminatweaks"
        cur="$(settings get system "$key" 2>/dev/null | tr -d '\r\n')"
        if [ -z "$cur" ]; then
            sleep 0.2
            cur="$(settings get system "$key" 2>/dev/null | tr -d '\r\n')"
        fi
        case ",$cur," in
            *",$pkg,"*) return 0 ;;
        esac
        if [ "$cur" = "null" ]; then
            [ "$allow_create" = "1" ] && settings put system "$key" "$pkg" >/dev/null 2>&1
        elif [ -n "$cur" ]; then
            settings put system "$key" "${cur},${pkg}" >/dev/null 2>&1
        fi
    }
    ensure_hyperos_csv "MILLET_NO_RESTRICT_APP" 1
    ensure_hyperos_csv "com.miui.game.allowlist" 0
fi

# Reuse a live watchdog from an earlier invocation, but never trust a stale
# PID that may have been recycled by an unrelated process.
if [ -f "$WATCHDOG_PID_FILE" ]; then
    OLD_WD_PID=$(cat "$WATCHDOG_PID_FILE" 2>/dev/null)
    if [ -n "$OLD_WD_PID" ] && [ "$OLD_WD_PID" != "$$" ] &&
        grep -qa "service.sh" "/proc/$OLD_WD_PID/cmdline" 2>/dev/null; then
        exit 0
    fi
    rm -f "$WATCHDOG_PID_FILE"
fi

# A fresh boot starts the daemon even if the previous session was stopped.
rm -f "$STOP_FLAG"

# Graceful shutdown (SIGTERM + wait up to 2.5s so luminad unlocks 0444 nodes and restores balance)
killall -15 luminad 2>/dev/null || pkill -15 -x luminad 2>/dev/null || true
killall -15 lumina-binder 2>/dev/null || pkill -15 -x lumina-binder 2>/dev/null || true

WAIT_COUNT=0
while [ "$WAIT_COUNT" -lt 5 ]; do
    if ! pidof luminad >/dev/null 2>&1 && ! pidof lumina-binder >/dev/null 2>&1; then
        break
    fi
    sleep 0.5
    WAIT_COUNT=$((WAIT_COUNT + 1))
done

killall -9 luminad 2>/dev/null || pkill -9 -x luminad 2>/dev/null || true
killall -9 lumina-binder 2>/dev/null || pkill -9 -x lumina-binder 2>/dev/null || true

rm -f /dev/socket/lumina.sock /dev/socket/lumina_ipc.sock /dev/socket/lumina_binder.sock
rm -f /data/local/tmp/lumina.sock /data/local/tmp/lumina_ipc.sock /data/local/tmp/lumina_binder.sock
rm -f /data/local/tmp/lumina.pid /data/local/tmp/lumina.alive
rm -f "$CONFIG_DIR/lumina.sock" "$CONFIG_DIR/lumina_binder.sock" "$CONFIG_DIR/luminad.pid" "$CONFIG_DIR/luminad.alive"

DAEMON_BIN=""
if [ -f "$MODDIR/bin/luminad" ]; then
    DAEMON_BIN="$MODDIR/bin/luminad"
elif [ -f "/data/adb/modules/luminatweaks/bin/luminad" ]; then
    DAEMON_BIN="/data/adb/modules/luminatweaks/bin/luminad"
fi

BINDER_BIN=""
if [ -f "$MODDIR/bin/lumina-binder" ]; then
    BINDER_BIN="$MODDIR/bin/lumina-binder"
elif [ -f "/data/adb/modules/luminatweaks/bin/lumina-binder" ]; then
    BINDER_BIN="/data/adb/modules/luminatweaks/bin/lumina-binder"
fi

if [ -n "$BINDER_BIN" ]; then
    chmod 755 "$BINDER_BIN"
    nohup "$BINDER_BIN" >/dev/null 2>&1 &
    sleep 1
fi

if [ -n "$DAEMON_BIN" ]; then
    chmod 755 "$DAEMON_BIN"
    nohup "$DAEMON_BIN" >/dev/null 2>&1 &
fi

if [ -f "$MODDIR/module.prop" ]; then
    sed -i "s|^description=.*|description=Daemon is starting.|" "$MODDIR/module.prop"
fi

# Clear bootloop counter only after daemon survives 40s post-launch.
(
    sleep 40
    if [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ]; then
        if [ -f "$STOP_FLAG" ] || pidof luminad >/dev/null 2>&1; then
            echo 0 > "$MODDIR/.bootcount"
            rm -f "$MODDIR/.bootloop_guard"
        fi
    fi
) >/dev/null 2>&1 &

(
    LAST_PID=""
    while true; do
        if [ -f "$STOP_FLAG" ] || [ -f "$MODDIR/disable" ] || [ -f "$MODDIR/remove" ]; then
            rm -f "$WATCHDOG_PID_FILE"
            exit 0
        fi

        if [ -n "$BINDER_BIN" ] && ! pidof lumina-binder >/dev/null 2>&1; then
            nohup "$BINDER_BIN" >/dev/null 2>&1 &
        fi

        if [ -n "$DAEMON_BIN" ] && ! pidof luminad >/dev/null 2>&1; then
            nohup "$DAEMON_BIN" >/dev/null 2>&1 &
        elif [ -n "$DAEMON_BIN" ] && [ -f "$HEARTBEAT_FILE" ]; then
            NOW=$(date +%s 2>/dev/null)
            MTIME=$(stat -c %Y "$HEARTBEAT_FILE" 2>/dev/null)
            if [ -n "$NOW" ] && [ -n "$MTIME" ] && [ $((NOW - MTIME)) -gt 20 ]; then
                sleep 5
                NOW=$(date +%s 2>/dev/null)
                MTIME=$(stat -c %Y "$HEARTBEAT_FILE" 2>/dev/null)
                if [ -n "$NOW" ] && [ -n "$MTIME" ] && [ $((NOW - MTIME)) -gt 20 ]; then
                    killall -15 luminad 2>/dev/null || pkill -15 -x luminad 2>/dev/null || true
                    sleep 5
                    if pidof luminad >/dev/null 2>&1; then
                        killall -9 luminad 2>/dev/null || pkill -9 -x luminad 2>/dev/null || true
                    fi
                fi
            fi
        fi

        CURRENT_PID=$(pidof luminad | awk '{print $1}')
        if [ "$CURRENT_PID" != "$LAST_PID" ]; then
            if [ -n "$CURRENT_PID" ]; then
                sed -i "s|^description=.*|description=Daemon is running (PID ${CURRENT_PID}).|" "$MODDIR/module.prop"
            else
                sed -i "s|^description=.*|description=Daemon is stopped.|" "$MODDIR/module.prop"
            fi
            LAST_PID="$CURRENT_PID"
        fi
        sleep 10
    done
) >/dev/null 2>&1 &

WD_PID=$!
echo "$WD_PID" > "$WATCHDOG_PID_FILE"
isolate_bg_pid "$WD_PID"

exit 0
