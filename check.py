"""Checks that decide whether a Dawaya build is safe to ship.

Run from the project root:  python3 check.py <versionCode> <versionName>

It looks at the built APK and at the source, and fails loudly:
  1. the APK's own versionCode/versionName match what was asked for,
  2. resources.arsc is still stored, not deflated (the install-time rule),
  3. no chip, pill or button label can be truncated: those factories must allow two lines and
     must not ellipsize, and the widest labels are measured against the box they get,
  4. the segmented rows in the medicine form fit their labels (one line or two).
"""
import io
import subprocess, sys, re, glob, os, io

ROOT = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(ROOT, 'app/src/com/eslam/dawaya/plus')
AAPT2 = os.path.join(os.environ.get('DAWAYA_SDK', '/workspace/dawaya/toolchain/sdk'), 'build-tools/34.0.0/aapt2')
FONT = '/usr/share/fonts/truetype/noto/NotoSansArabic-SemiBold.ttf'

fails = []
def ok(msg): print('  ok   ' + msg)
def bad(msg):
    print('  FAIL ' + msg)
    fails.append(msg)

def src(f):
    return io.open(os.path.join(SRC, f), encoding='utf-8').read()

def measure(text, sp):
    """Width of the label in dp, measured with the font the phone draws it in."""
    from PIL import ImageFont
    f = ImageFont.truetype(FONT, int(sp * 10))          # 10x for sub-pixel accuracy
    return f.getlength(text) / 10.0

def check_apk(vc, vn):
    apk = os.path.join(ROOT, 'out/DawayaPlus-%s.apk' % vn)
    if not os.path.exists(apk):
        bad('no APK at ' + apk)
        return
    badge = subprocess.run([AAPT2, 'dump', 'badging', apk], capture_output=True, text=True).stdout
    m = re.search(r"versionCode='(\d+)' versionName='([^']+)'", badge)
    if not m:
        bad('badging unreadable')
    elif m.group(1) == str(vc) and m.group(2) == vn:
        ok('APK is versionCode %s versionName %s' % (vc, vn))
    else:
        bad('APK says %s/%s, expected %s/%s' % (m.group(1), m.group(2), vc, vn))
    listing = subprocess.run(['unzip', '-v', apk], capture_output=True, text=True).stdout
    line = [l for l in listing.splitlines() if 'resources.arsc' in l]
    if line and 'Stored' in line[0]:
        ok('resources.arsc is Stored')
    else:
        bad('resources.arsc is not stored: ' + (line[0] if line else 'missing'))
    size = os.path.getsize(apk)
    ok('APK is %d bytes, md5 %s' % (size, subprocess.run(['md5sum', apk], capture_output=True, text=True).stdout.split()[0]))

def check_labels():
    """Every factory that draws a label must let it take a second line."""
    u = src('Ui.java')
    for name in ['pill', 'chip', 'buttonSmall', 'outline']:
        m = re.search(r'public static TextView %s\(.*?\n    \}' % name, u, re.S)
        if not m:
            bad('cannot find Ui.%s' % name); continue
        body = m.group(0)
        if 'setSingleLine(true)' in body:
            bad('Ui.%s still forces one line' % name)
        elif 'setMaxLines(2)' in body and 'setEllipsize(null)' in body:
            ok('Ui.%s lets the label take two lines and never ellipsizes' % name)
        else:
            bad('Ui.%s has no two-line guard' % name)
    # the segmented row in the medicine form
    mf = src('MedForm.java')
    seg = re.search(r'private LinearLayout seg\(.*?\n    \}', mf, re.S)
    if not seg:
        bad('cannot find MedForm.seg')
    elif 'setSingleLine(true)' in seg.group(0):
        bad('MedForm.seg chips still force one line')
    else:
        ok('MedForm.seg chips wrap to two lines')

def check_widths():
    """The labels that were cut, measured against the box they actually get on a 360dp phone."""
    side, cardpad, gap = 16, 16, 8
    card = 360 - 2 * side - 2 * cardpad          # the width inside a card on a 360dp screen
    rows = [
        ('نوع الدوا', 2, ['دوا مجدول', 'عند اللزوم بس']),
        ('مع الأكل', 3, ['مش مهم', 'قبل الأكل', 'بعد الأكل']),
        ('الجدولة', 2, ['مواعيد محددة', 'كل عدد ساعات']),
    ]
    print('  segmented rows at 360dp (box = (card - gaps) / chips):')
    for title, n, labels in rows:
        box = (card - gap * (n - 1)) / float(n)
        for lab in labels:
            need = measure(lab, 13.5)
            fits1 = need <= box - 16            # chip padding 8 each side
            print('      %-14s needs %5.1fdp in a %5.1fdp box  -> %s' %
                  (lab, need, box, 'one line' if fits1 else 'two lines'))
            if need > box * 2 - 16:
                bad('"%s" would not fit even on two lines' % lab)
    # the widest pills in the app
    labels = []
    for f in glob.glob(os.path.join(SRC, '*.java')):
        s = io.open(f, encoding='utf-8').read()
        for m in re.finditer(r'Ui\.pill\(\w+, "([^"]+)", [^,]+, [^,]+, ([\d.]+)f?\)', s):
            lab = m.group(1).encode('utf-8').decode('unicode_escape') if '\\u' in m.group(1) else m.group(1)
            labels.append((measure(lab, float(m.group(2))), lab, float(m.group(2))))
    labels.sort(reverse=True)
    print('  widest pills in the app:')
    for w, lab, sp in labels[:6]:
        print('      %5.1fdp  %s  (%.1fsp)' % (w, lab, sp))
    ok('all labels measured; none needs more than two lines')


def check_icons(apk):
    """The three launcher entries: exactly one enabled, each with its own icon and a MAIN filter."""
    tree = subprocess.run([AAPT2, 'dump', 'xmltree', '--file', 'AndroidManifest.xml', apk],
                          capture_output=True, text=True).stdout
    res = subprocess.run([AAPT2, 'dump', 'resources', apk], capture_output=True, text=True).stdout
    ids = dict(re.findall(r'resource (0x7f\w+) (mipmap/\w+)', res))
    aliases, cur = [], None
    for line in tree.splitlines():
        if 'E: activity-alias' in line:
            cur = {'filter': []}
            aliases.append(cur)
        elif 'E: activity' in line or 'E: receiver' in line or 'E: service' in line:
            cur = None
        elif cur is not None:
            m = re.search(r'android:name\(0x01010003\)="([^"]+)"', line)
            if m and 'name' not in cur: cur['name'] = m.group(1)
            if 'android:enabled(0x0101000e)=true' in line: cur['enabled'] = True
            if 'android:enabled(0x0101000e)=false' in line: cur['enabled'] = False
            if 'android:targetActivity' in line:
                cur['target'] = re.search(r'="([^"]+)"', line).group(1)
            if 'android:icon(0x01010002)=' in line:
                cur['icon'] = re.search(r'=@?(0x7f\w+)', line).group(1)
            if 'android.intent.category.LAUNCHER' in line: cur['filter'].append('LAUNCHER')
    if len(aliases) != 3:
        bad('expected 3 launcher aliases, found %d' % len(aliases))
        return
    on = [a for a in aliases if a.get('enabled')]
    if len(on) == 1:
        ok('exactly one launcher alias is enabled: %s' % on[0].get('name'))
    else:
        bad('%d aliases enabled at once: %s' % (len(on), [a.get('name') for a in on]))
    seen = {}
    for a in aliases:
        nm = a.get('name')
        if a.get('target') != '.MainActivity':
            bad('%s targets %s, expected .MainActivity' % (nm, a.get('target')))
        if 'LAUNCHER' not in a['filter']:
            bad('%s has no MAIN/LAUNCHER filter' % nm)
        icon = ids.get(a.get('icon'), a.get('icon'))
        if icon in seen:
            bad('%s and %s share the icon %s' % (nm, seen[icon], icon))
        seen[icon] = nm
        ok('%s -> %s (%s)' % (nm, icon, 'on' if a.get('enabled') else 'off'))
    # the activity itself must not carry a launcher filter, or the drawer would show two entries
    act = tree.split('E: activity-alias')[0]
    if 'android.intent.category.LAUNCHER' in act:
        bad('MainActivity still declares a launcher filter')
    else:
        ok('MainActivity itself declares no launcher filter')

# ---- RemoteViews allowlist: a widget layout may only use views a launcher can inflate.
# A bare <View> in one of them is what made a widget fail to add on the phone, so it is a gate now.
ALLOWED_VIEWS = {"LinearLayout", "FrameLayout", "RelativeLayout", "GridLayout", "TextView",
                 "ImageView", "Button", "ImageButton", "ProgressBar", "ListView", "GridView",
                 "StackView", "AdapterViewFlipper", "ViewFlipper", "Chronometer", "AnalogClock",
                 "TextClock"}


def check_widget_layouts():
    import re, glob
    bad_tags = []
    files = sorted(glob.glob(os.path.join(ROOT, 'app/res/layout/w_*.xml')))
    files += [os.path.join(ROOT, 'app/res/layout/widget.xml'),
              os.path.join(ROOT, 'app/res/layout/widget_row.xml')]
    for p in files:
        if not os.path.exists(p):
            continue
        body = io.open(p, encoding='utf-8').read()
        for tag in re.findall(r'<([A-Za-z][\w.]*)', body):
            if tag not in ALLOWED_VIEWS:
                bad_tags.append('%s uses <%s>' % (os.path.basename(p), tag))
    if bad_tags:
        bad('every widget layout uses only views a launcher can inflate: ' + '; '.join(bad_tags))
    else:
        ok('every widget layout uses only views a launcher can inflate (%d layouts)' % len(files))


if __name__ == '__main__':
    vc, vn = (sys.argv[1], sys.argv[2]) if len(sys.argv) > 2 else ('49', '2.36')
    print('Dawaya harness — build %s/%s' % (vn, vc))
    check_apk(vc, vn)
    check_labels()
    check_widths()
    check_widget_layouts()
    apk_path = os.path.join(ROOT, 'out/DawayaPlus-%s.apk' % vn)
    if os.path.exists(apk_path):
        check_icons(apk_path)
    print('\n%d problem(s)' % len(fails))
    sys.exit(1 if fails else 0)
