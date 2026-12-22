#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Static checks for the unit-change guard (2.56).

The app cannot be run here, so every check reads the source that would run and
asserts the exact shape of the rule. Anything this file cannot prove is listed
in the report as unverified.
"""
import io, os, re, sys

SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'app/src/com/eslam/dawaya/plus/')
med = io.open(SRC + 'MedForm.java', encoding='utf-8').read()
cab = io.open(SRC + 'CabinetForm.java', encoding='utf-8').read()
fails = []

def ok(cond, label):
    print(('  ok   ' if cond else '  FAIL ') + label)
    if not cond:
        fails.append(label)

def save_body(src):
    i = src.index('    private void save() {')
    # brace matching from the opening brace of the method
    j = src.index('{', i)
    d = 0
    for k in range(j, len(src)):
        if src[k] == '{':
            d += 1
        elif src[k] == '}':
            d -= 1
            if d == 0:
                return src[i:k]
    return src[i:]

ms = save_body(med)
cs = save_body(cab)

print('medicine form (MedForm)')
ok('askUnitChange' in ms, 'the save asks about the unit at all')
g = re.search(r'if \(med != null && !unitConfirmed && wasBalance > 0 && !wasUnit\.equals\(medUnit\)\)', ms)
ok(g is not None, 'the question fires only for an existing record, a changed unit and a balance above zero')
ok('askUnitChange(med, wasUnit, wasBalance, medUnit);' in ms, 'it passes the stored number, not the typed one')
ok(ms.index('wasUnit = med == null') < ms.index('m.unit = medUnit'), 'the old unit is read before the record is overwritten')
ok(ms.index('wasBalance = med == null') < ms.index('m.inventoryLeft ='), 'the old balance is read before the record is overwritten')
ok(ms.index('askUnitChange(med, wasUnit, wasBalance, medUnit);') < ms.index('commit(m, null);'), 'the question comes before anything is written')
ok('return;' in ms[ms.index('askUnitChange(med, wasUnit, wasBalance, medUnit);'):ms.index('commit(m, null);')], 'no write happens on the way to the question')

print('the one question')
body = med[med.index('private void askUnitChange'):]
body = body[:body.index('\n    /**', 10) if '\n    /**' in body[10:] else len(body)]
ok('setTitle("الوحدة اتغيرت")' in body, 'the dialog is titled plainly')
ok('الرصيد دلوقتي ' in body and 'زي ما هو' in body, 'it shows the stored number in the old unit and names the new unit')
ok('سيب الرقم زي ما هو' in body and 'هحدد الكمية من جديد' in body, 'both answers are offered in his words')
pos = body[body.index('setPositiveButton'):body.index('setNegativeButton')]
neg = body[body.index('setNegativeButton'):]
ok('unitConfirmed = true;' in pos and 'save();' in pos, '«سيب الرقم» answers the question and saves')
ok('save()' not in neg and 'commit(' not in neg, '«هحدد الكمية» writes nothing')
ok('balance.requestFocus();' in neg and 'balance.selectAll();' in neg, '«هحدد الكمية» puts the cursor in the balance box')
ok('setCancelable' not in body, 'there is no third way out of the question')

print('the cabinet form (CabinetForm) follows the same rule')
ok('askUnitChange(med, Units.base(med.unit), unit);' in cs, 'the same question fires there')
ok(cs.index('askUnitChange(med, Units.base(med.unit), unit);') < cs.index('m.unit = unit;'), 'before the unit is written')
ok(cs.index('askUnitChange(med, Units.base(med.unit), unit);') < cs.index('Db.get(host).saveMed(m);'), 'and before the record is saved')
ok('unitConfirmed = true;' in cab and 'save();' in cab, 'its «سيب الرقم» answer saves')

print('no third path writes a unit')
writes = [f for f in ('MedForm.java', 'CabinetForm.java', 'MedsScreen.java', 'CabinetScreen.java',
                      'TodayScreen.java', 'MoreScreen.java', 'Db.java', 'Alarm.java', 'Widgets.java')
          if re.search(r'\bm\.unit = ', io.open(SRC + f, encoding='utf-8').read())]
ok(sorted(writes) == ['CabinetForm.java', 'Db.java', 'MedForm.java'], 'only the two forms and the database loader write a unit: ' + ', '.join(sorted(writes)))
ok(med.count('unitConfirmed = false;') >= 1 and cab.count('unitConfirmed = false;') >= 1, 'the answer is not remembered for the next save on the same form')

print('nothing converts between units')
for f in ('MedForm.java', 'CabinetForm.java', 'Units.java'):
    s = io.open(SRC + f, encoding='utf-8').read()
    ok(not re.search(r'\bdrops?\b|\b20\s*\*|/\s*20\b|\*\s*20\b', s, re.I), f + ' has no drops-to-mL arithmetic')

print()
if fails:
    print('%d problem(s)' % len(fails))
    sys.exit(1)
print('0 problem(s)')
