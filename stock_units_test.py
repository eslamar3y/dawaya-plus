"""Adding stock in the unit he actually holds, converted to tablets.

The conversion and the guard are read from MedForm.save(); the arithmetic is run here against
the same numbers the fields would produce. Not a device run.
"""
import io, sys
fails = 0
def check(name, ok, detail):
    global fails
    print(("  ok   " if ok else "  FAIL ") + name + "\n         " + detail)
    if not ok: fails += 1

src = io.open("app/src/com/eslam/dawaya/plus/MedForm.java", encoding="utf-8").read()

check("one amount field, unit-driven chips",
      "String[] names = {medUnit, \"علبة\", \"شريط\"};" in src and "addAmount" in src and "addUnit" in src,
      "the amount sits beside the medicine's own unit, plus علبة and شريط for solids")
check("the strip size is asked for, not refused",
      "askStripSize();" in src and "اكتب الأول كام قرص في الشريط" in src,
      "a missing strip size focuses that field and says why, instead of blocking the save")

def per_box(strips, tabs): return strips * tabs
def convert(amount, unit, strips, tabs, liquid=False):
    """The branch MedForm.save() takes, in the same order. unit: 0 the medicine's own, 1 box, 2 strip."""
    pb, ps = per_box(strips, tabs), tabs
    if amount <= 0: return 0
    if unit == 0: return amount
    if unit == 2: return None if (liquid or ps <= 0) else amount * ps
    return None if (liquid or pb <= 0) else amount * pb

cases = [
    ("two tablets in its own unit", 2, 0, 2, 10, 2),
    ("two strips of a 10-strip box", 2, 2, 2, 10, 20),
    ("one whole box", 1, 1, 2, 10, 20),
    ("three strips, strips per box unknown", 3, 2, 0, 10, 30),
    ("two tablets, package unknown", 2, 0, 0, 0, 2),
]
for label, amount, unit, strips, tabs, want in cases:
    got = convert(amount, unit, strips, tabs)
    check(label, got == want, "amount %d, unit %d, %dx%d -> %s tablets (want %d)"
          % (amount, unit, strips, tabs, got, want))

check("a box with no strip size asks first",
      convert(1, 1, 0, 0) is None and convert(1, 2, 2, 0) is None,
      "whole box or strip with no tablets-per-strip -> None, so the save stops and asks")
check("the balance stays in tablets",
      "m.inventoryLeft = Math.max(0, typed + add);" in src,
      "what is added is converted, then added to a balance that is counted in tablets")
ml_cases = [
    ("10 ml of a liquid in its own unit", 10, 0, 0, 0, True, 10),
    ("a whole box on a liquid", 1, 1, 2, 10, True, None),
    ("a strip on a liquid", 1, 2, 2, 10, True, None),
    ("tablets are unaffected", 2, 2, 2, 10, False, 20),
]
for label, amount, unit, strips, tabs, liquid, want in ml_cases:
    got = convert(amount, unit, strips, tabs, liquid)
    check(label, got == want, "amount %d, unit %d, liquid=%s -> %s (want %s)"
          % (amount, unit, liquid, got, want))
check("one unit list everywhere",
      "public static final String[] ALL = {\"قرص\", \"كبسولة\", \"شريط\", \"علبة\", \"مل\", \"نقطة\"};"
      in io.open("app/src/com/eslam/dawaya/plus/Units.java", encoding="utf-8").read()
      and "private static final String[] UNITS = Units.ALL;" in
      io.open("app/src/com/eslam/dawaya/plus/CabinetForm.java", encoding="utf-8").read()
      and "Units.ALL[base]" in src,
      "one list of six units, read by the medicine form and the cabinet alike")
check("a liquid hides the package fields",
      "packBox.setVisibility(liquid ? View.GONE : View.VISIBLE);" in src
      and "t.setVisibility(i > 0 && liquid ? View.GONE : View.VISIBLE);" in src,
      "for مل or نقطة the strips and tablets-per-strip fields and the box/strip chips go away")
check("the balance is kept in the medicine's own unit",
      'm.unit = medUnit;' in src and 'balUnitView.setText(medUnit);' in src,
      "a liquid saves unit مل and its balance box says مل, a tablet medicine says قرص")
check("money is only logged for whole boxes",
      "buyBoxes = (addUnit == 0 && perBox > 0) ? typedAmount : 0;" in src,
      "a partial box moves the stock but adds no purchase row, so no price is invented")
print("\n%d problem(s)" % fails)
sys.exit(1 if fails else 0)
