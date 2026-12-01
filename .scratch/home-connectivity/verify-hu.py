import argparse
import ipaddress
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


PACKAGE = 'app.coon'
PERMISSION = 'android.permission.ACCESS_COARSE_LOCATION'
NATIVE = 'com.flyme.auto.connectivitysettings.ui.ConnectSettingsActivity'


def bounds(node):
    values = list(map(int, re.findall(r'-?\d+', node.get('bounds', ''))))
    return tuple(values) if len(values) == 4 else None


def labels(root):
    return [n.get(key, '') for n in root.iter('node') for key in ('text', 'content-desc') if n.get(key)]


def contains_token(values, expected):
    if not expected:
        return False
    pattern = re.compile(r'(?:^|[,;|\n])\s*' + re.escape(expected) + r'\s*(?=$|[,;|\n])')
    for value in values:
        if value.strip() == expected:
            return True
        aggregate = re.fullmatch(r'(Wi-Fi|Bluetooth) (.+)', value.strip(), re.DOTALL)
        if aggregate and not aggregate.group(2).startswith((',', ';', '|', '\n')):
            title = aggregate.group(2)
            if aggregate.group(1) == 'Wi-Fi':
                with_ip = re.fullmatch(r'(.+) (\d+\.\d+\.\d+\.\d+)', title, re.DOTALL)
                if with_ip:
                    try:
                        ipaddress.IPv4Address(with_ip.group(2))
                    except ipaddress.AddressValueError:
                        pass
                    else:
                        title = with_ip.group(1)
                        if expected == with_ip.group(2):
                            return True
            if title == expected:
                return True
        elif pattern.search(value) is not None:
            return True
    return False


def native_resumed(lines):
    for line in lines:
        for package, activity in re.findall(r'([\w.]+)/([\w.$]+)', line):
            expanded = package + activity if activity.startswith('.') else activity
            if package == 'com.flyme.auto.connectivitysettings' and expanded == NATIVE:
                return True
    return False


class Harness:
    def __init__(self, args):
        self.args = args
        self.results = []
        self.index = 0
        self.remote = '/sdcard/coon-hu-verify-' + str(os.getpid()) + '.xml'

    def adb(self, *args):
        result = subprocess.run(['adb', '-s', self.args.serial, *args], stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, timeout=45)
        if result.returncode:
            raise RuntimeError('ADB command failed: ' + ' '.join(args[:2]))
        return result.stdout

    def shell(self, *args):
        return self.adb('shell', *args).decode(errors='replace').strip()

    def record(self, name, status, detail=''):
        self.results.append(dict(check=name, status=status, detail=detail))
        (self.args.output / 'results.json').write_text(json.dumps(self.results, indent=2) + '\n')
        print(status + ': ' + name + (': ' + detail if detail else ''), flush=True)

    def check(self, name, condition):
        self.record(name, 'PASS' if condition else 'FAIL')
        if not condition:
            raise RuntimeError('Assertion failed: ' + name)

    def capture(self, name, allow_missing_hierarchy=False):
        self.index += 1
        stem = self.args.output / ('%02d-' % self.index + name)
        time.sleep(self.args.settle)
        for attempt in range(4):
            try:
                self.shell('rm', '-f', self.remote)
                self.shell('uiautomator', 'dump', self.remote)
                data = self.adb('exec-out', 'cat', self.remote)
                root = ET.fromstring(data)
                if not list(root.iter('node')):
                    raise ValueError('Empty hierarchy')
                stem.with_suffix('.xml').write_bytes(data)
                stem.with_suffix('.png').write_bytes(self.adb('exec-out', 'screencap', '-p'))
                return root
            except (RuntimeError, subprocess.TimeoutExpired, ET.ParseError, ValueError):
                time.sleep(.6)
        stem.with_suffix('.png').write_bytes(self.adb('exec-out', 'screencap', '-p'))
        if allow_missing_hierarchy:
            return None
        raise RuntimeError('UI hierarchy unavailable after four attempts')

    def tap(self, box):
        x1, y1, x2, y2 = box
        self.shell('input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2))

    def tap_label(self, root, text):
        candidates = [n for n in root.iter('node') if text in (n.get('text'), n.get('content-desc')) and bounds(n)]
        if not candidates:
            raise RuntimeError('Required navigation control unavailable')
        self.tap(bounds(candidates[0]))

    def launch(self):
        self.shell('am', 'start', '-W', '-n', PACKAGE + '/.MainActivity')

    def home(self, root):
        self.check('home visible', 'A1 · Chế độ lái & vô lăng' in labels(root))

    def permission(self):
        package = self.shell('dumpsys', 'package', PACKAGE)
        match = re.search(re.escape(PERMISSION) + r': granted=(true|false), flags=\[([^\]]*)\]', package)
        if not match:
            requested = re.search(r'(?ms)^\s*requested permissions:\s*\n(.*?)(?=^\s*[^\s][^\n]*:\s*(?:\n|$)|\Z)', package)
            if requested and re.search(r'(?m)^\s*' + re.escape(PERMISSION) + r'\s*$', requested.group(1)):
                return False, set()
            raise RuntimeError('Cannot determine coarse runtime permission and flags')
        return match.group(1) == 'true', set(re.findall(r'[A-Z_]+', match.group(2)))

    def permission_prompt(self, root):
        return any('permission_deny' in n.get('resource-id', '') or
                   n.get('resource-id') == 'com.android.packageinstaller:id/btn_revoke'
                   for n in root.iter('node'))

    def deny(self, root):
        candidates = [n for n in root.iter('node') if n.get('resource-id', '').endswith('/permission_deny_button') or
                      n.get('resource-id') == 'com.android.packageinstaller:id/btn_revoke']
        if len(candidates) != 1 or not bounds(candidates[0]):
            raise RuntimeError('Expected runtime permission denial button unavailable')
        self.tap(bounds(candidates[0]))
        root = self.capture('permission-denied')
        self.check('coarse permission denied through system UI', not self.permission()[0])
        return root

    def tile_box(self, root, kind):
        nodes = [n for n in root.iter('node') if n.get('package') == PACKAGE and bounds(n)]
        explicit = [n for n in nodes if n.get('clickable') == 'true' and
                    re.search(r'wi[\s_-]*fi' if kind == 'wifi' else 'bluetooth',
                              n.get('content-desc', '') + ' ' + n.get('resource-id', ''), re.I)]
        if len(explicit) == 1:
            return bounds(explicit[0])
        homes = [n for n in nodes if n.get('class', '').endswith('.HomeScreen')]
        if len(homes) != 1:
            raise RuntimeError('No unique HomeScreen geometry; add tile content descriptions')
        x1, y1, x2, y2 = bounds(homes[0])
        x = x1 + 32 + (320 if kind == 'bluetooth' else 0)
        box = (x, y2 - 117, x + 296, y2 - 32)
        if box[2] > x2 or box[1] < y1:
            raise RuntimeError('HomeScreen geometry does not fit current native layout')
        self.record('tile geometry ' + kind, 'INFO', 'HomeScreen pixel constants: padding 32, width 296, gap 24, height 85')
        return box

    def tile_labels(self, root, kind):
        x1, y1, x2, y2 = self.tile_box(root, kind)
        nodes = [n for n in root.iter('node') if bounds(n) and
                 x1 <= (bounds(n)[0] + bounds(n)[2]) / 2 <= x2 and
                 y1 <= (bounds(n)[1] + bounds(n)[3]) / 2 <= y2]
        return [n.get(key, '') for n in nodes for key in ('text', 'content-desc') if n.get(key)]

    def network(self):
        dump = self.shell('dumpsys', 'wifi')
        match = re.search(r'(?:mWifiInfo|WifiInfo)[^\n]*?SSID: (.*?), BSSID:', dump)
        ssid = match.group(1).strip().strip('"') if match else None
        if ssid in ('<unknown ssid>', '0x', ''):
            ssid = None
        interface = self.args.wifi_interface
        if not interface:
            match = re.search(r'mInterfaceName\s*[:=]\s*(\w+)', dump)
            interface = match.group(1) if match else 'wlan0'
        output = self.shell('ip', '-o', '-4', 'addr', 'show', 'dev', interface)
        addresses = re.findall(r'\binet (\d+\.\d+\.\d+\.\d+)/', output)
        addresses = [address for address in addresses if not ipaddress.ip_address(address).is_loopback]
        if not addresses:
            raise RuntimeError('No Wi-Fi interface IPv4; connected-state test prerequisite missing')
        return ssid, addresses

    def bluetooth_name(self):
        if self.args.expected_bt_name:
            return self.args.expected_bt_name
        dump = self.shell('dumpsys', 'bluetooth_manager')
        names = set()
        for line in dump.splitlines():
            if re.search(r'(?i)(?:m?ConnectionState\s*[:=]\s*(?:2|CONNECTED)\b|\bstate\s*[:=]\s*CONNECTED\b)', line):
                match = re.search(r'(?i)(?:m?Name|deviceName)\s*[:=]\s*(.*?)(?:,|\}|$)', line)
                if match:
                    names.add(match.group(1).strip().strip('"'))
        if len(names) != 1:
            raise RuntimeError('Bluetooth dump has no unambiguous connected name; pass --expected-bt-name from current verified dump')
        return names.pop()

    def assert_state(self, root, phase, require_actual=False, require_fallback=False):
        self.home(root)
        ssid, addresses = self.network()
        wifi = self.tile_labels(root, 'wifi')
        bluetooth = self.tile_labels(root, 'bluetooth')
        bt_name = self.bluetooth_name()
        has = contains_token
        self.check(phase + ' Wi-Fi IPv4 matches shell interface', any(has(wifi, address) for address in addresses))
        if require_actual:
            self.check(phase + ' shell exposes actual SSID', bool(ssid) and ssid != 'Wi-Fi')
            self.check(phase + ' actual SSID rendered', bool(ssid) and has(wifi, ssid))
        elif require_fallback:
            self.check(phase + ' denied-permission Wi-Fi fallback', has(wifi, 'Wi-Fi'))
        else:
            self.check(phase + ' connected Wi-Fi title', has(wifi, 'Wi-Fi') or bool(ssid) and has(wifi, ssid))
        self.check(phase + ' connected Bluetooth name matches expectation', has(bluetooth, bt_name))

    def panel(self, root, kind, iteration):
        self.tap(self.tile_box(root, kind))
        native = self.capture('native-' + kind + '-' + str(iteration), allow_missing_hierarchy=True)
        activity = self.shell('dumpsys', 'activity', 'activities')
        resumed = [line for line in activity.splitlines() if 'mResumedActivity' in line or 'topResumedActivity' in line]
        (self.args.output / ('activity-' + kind + '-' + str(iteration) + '.txt')).write_text('\n'.join(resumed) + '\n')
        self.check(kind + ' tile opens native ConnectSettingsActivity', native_resumed(resumed))
        pattern = r'^(?:wi[\s-]*fi|wlan)$' if kind == 'wifi' else r'^(?:bluetooth|蓝牙)$'
        selected = [] if native is None else [n for n in native.iter('node') if
                    n.get('selected') == 'true' or n.get('checked') == 'true']
        proven = any(re.search(pattern, node.get(key, '').strip(), re.I)
                     for node in selected for key in ('text', 'content-desc'))
        self.record(kind + ' native tab selected', 'PASS' if proven else 'UNVERIFIED',
                    '' if proven else 'Inspect matching native screenshot; ' +
                    ('hierarchy unavailable after bounded retries' if native is None else 'hierarchy has no selected-tab proof'))
        self.shell('input', 'keyevent', '4')
        root = self.capture('return-' + kind + '-' + str(iteration))
        self.home(root)
        return root

    def run(self):
        initial = self.permission()
        changed = False
        self.record('initial coarse permission', 'INFO', 'granted' if initial[0] else 'denied; preserved unless --permission-cycle')
        try:
            if self.args.permission_cycle:
                changed = True
                if initial[0]:
                    self.shell('pm', 'revoke', PACKAGE, PERMISSION)
                if initial[1]:
                    try:
                        self.shell('pm', 'clear-permission-flags', PACKAGE, PERMISSION, 'user-set', 'user-fixed')
                    except RuntimeError:
                        self.record('permission flag preparation', 'UNVERIFIED', 'Firmware does not support clearing permission flags; preserving them')
            self.launch()
            root = self.capture('launch')
            if self.permission_prompt(root):
                if not self.args.permission_cycle:
                    raise RuntimeError('Permission prompt visible; rerun with explicit --permission-cycle to deny and test fallback')
                root = self.deny(root)
            elif self.args.permission_cycle:
                self.record('coarse permission denied through system UI', 'UNVERIFIED',
                            'No runtime prompt appeared; a prior one-time request may suppress it. '
                            'Continuing revoked-permission fallback and explicit-grant checks without clearing app data')
                self.check('coarse permission remains revoked for fallback check', not self.permission()[0])
            self.assert_state(root, 'initial', require_fallback=self.args.permission_cycle)
            if self.args.permission_cycle:
                self.shell('pm', 'grant', PACKAGE, PERMISSION)
                self.check('coarse permission explicitly granted to app.coon', self.permission()[0])
                self.shell('input', 'keyevent', '3')
                self.launch()
                root = self.capture('granted-foreground')
                self.assert_state(root, 'granted refresh', require_actual=True)
            for iteration in range(1, 3):
                for kind in ('wifi', 'bluetooth'):
                    root = self.panel(root, kind, iteration)
                    self.assert_state(root, 'return ' + kind + ' ' + str(iteration), require_actual=self.args.permission_cycle)
            self.tap_label(root, 'Ứng dụng')
            away = self.capture('navigate-apps')
            self.check('navigation leaves home', 'A1 · Chế độ lái & vô lăng' not in labels(away))
            self.shell('input', 'keyevent', '4')
            root = self.capture('navigation-back')
            self.assert_state(root, 'navigation refresh', require_actual=self.args.permission_cycle)
            self.shell('input', 'keyevent', '3')
            self.capture('background')
            self.launch()
            root = self.capture('foreground-refresh')
            self.assert_state(root, 'foreground refresh', require_actual=self.args.permission_cycle)
        finally:
            if changed:
                try:
                    self.shell('pm', 'grant' if initial[0] else 'revoke', PACKAGE, PERMISSION)
                    restored = self.permission()
                    self.check('initial coarse permission grant restored', restored[0] == initial[0])
                    if restored[1] != initial[1]:
                        try:
                            self.shell('pm', 'clear-permission-flags', PACKAGE, PERMISSION, 'user-set', 'user-fixed')
                            for flag in ('USER_SET', 'USER_FIXED'):
                                if flag in initial[1]:
                                    self.shell('pm', 'set-permission-flags', PACKAGE, PERMISSION, flag.lower().replace('_', '-'))
                        except RuntimeError:
                            self.record('initial coarse permission flags restored', 'UNVERIFIED', 'Firmware does not support permission flag commands; grant state restored but user decision flags may remain')
                        else:
                            self.check('initial coarse permission and flags restored', self.permission() == initial)
                    else:
                        self.check('initial coarse permission and flags restored', restored == initial)
                except (RuntimeError, subprocess.TimeoutExpired):
                    self.record('permission restoration', 'FAIL', 'Manual review needed for app.coon coarse location permission')
            try:
                self.shell('rm', '-f', self.remote)
            except (RuntimeError, subprocess.TimeoutExpired):
                self.record('temporary device XML cleanup', 'UNVERIFIED')


def main():
    parser = argparse.ArgumentParser(description='HU connected-state integration checks. XML/screenshots may contain private network/device names; evidence is owner-only. No radio/location toggles or broadcasts.')
    parser.add_argument('--serial', help='Defaults to the sole connected adb device')
    parser.add_argument('--output', type=Path, help='New or empty evidence directory under this script directory')
    parser.add_argument('--expected-bt-name', help='Current connected name verified from a device dump; never printed')
    parser.add_argument('--wifi-interface', help='Override detected Wi-Fi interface (default wlan0)')
    parser.add_argument('--permission-cycle', action='store_true', help='Explicitly authorize temporary coarse permission revoke, UI denial, grant, and restoration; default preserves permission')
    parser.add_argument('--settle', type=float, default=1.0)
    args = parser.parse_args()
    if not args.serial:
        result = subprocess.run(['adb', 'devices'], capture_output=True, text=True, timeout=15, check=True)
        devices = re.findall(r'^(\S+)\s+device$', result.stdout, re.M)
        if len(devices) != 1:
            parser.error('Specify --serial unless exactly one adb device is connected')
        args.serial = devices[0]
    base = Path(__file__).resolve().parent
    args.output = (args.output or base / ('evidence-' + time.strftime('%Y%m%d-%H%M%S'))).resolve()
    if base not in args.output.parents:
        parser.error('Evidence must remain beneath the harness directory')
    if args.output.exists() and any(args.output.iterdir()):
        parser.error('Evidence directory must be new or empty')
    os.umask(0o077)
    args.output.mkdir(parents=True, mode=0o700, exist_ok=True)
    args.output.chmod(0o700)
    harness = Harness(args)
    try:
        harness.run()
    except (RuntimeError, subprocess.TimeoutExpired, OSError) as error:
        detail = str(error) if isinstance(error, RuntimeError) else type(error).__name__
        harness.record('execution', 'FAIL', detail)
    statuses = {result['status'] for result in harness.results}
    return 1 if 'FAIL' in statuses else 2 if 'UNVERIFIED' in statuses else 0


if __name__ == '__main__':
    sys.exit(main())
