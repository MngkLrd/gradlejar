"""Validate the bilingual Sleep Debt Patchouli book against registered content."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
BOOK_ROOT = RES / "assets/sleepdebt/patchouli_books/sleep_guide"
BOOK = RES / "data/sleepdebt/patchouli_books/sleep_guide/book.json"
ITEMS_JAVA = ROOT / "src/main/java/dev/minemods/sleepdebt/registry/ModItems.java"
MODEL_ROOT = RES / "assets/sleepdebt/models/item"
RECIPE_ROOT = RES / "data/sleepdebt/recipe"

def read(path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:
        raise SystemExit(f"Invalid JSON: {path.relative_to(ROOT)}: {exc}")

book = read(BOOK)
if book.get("use_resource_pack") is not True:
    raise SystemExit("Patchouli 1.20+ books must use resource-pack content")
if book.get("dont_generate_book") is not True:
    raise SystemExit("Sleep Debt uses its own FieldGuideItem; Patchouli must not generate a duplicate")
if book.get("custom_book_item") != "sleepdebt:field_guide":
    raise SystemExit("book.json custom_book_item must point to sleepdebt:field_guide")
if not (MODEL_ROOT / "field_guide.json").is_file():
    raise SystemExit("Missing real field-guide item model")

items_source = ITEMS_JAVA.read_text(encoding="utf-8")
registered = set(re.findall(r'ITEMS\.register(?:SimpleItem)?\(\s*"([a-z0-9_]+)"', items_source))
if "field_guide" not in registered:
    raise SystemExit("Field guide item is not registered")

locale_sets = {}
spotlights = set()
recipe_refs = set()
for locale in ("en_us", "ru_ru"):
    base = BOOK_ROOT / locale
    categories = {p.stem for p in (base / "categories").glob("*.json")}
    entries = {p.stem for p in (base / "entries").glob("*.json")}
    if not categories or not entries:
        raise SystemExit(f"{locale}: missing categories or entries")
    locale_sets[locale] = (categories, entries)
    for path in (base / "categories").glob("*.json"):
        read(path)
    for path in (base / "entries").glob("*.json"):
        entry = read(path)
        category = entry.get("category", "")
        if not category.startswith("sleepdebt:") or category.split(":", 1)[1] not in categories:
            raise SystemExit(f"{path.relative_to(ROOT)}: unknown category {category}")
        pages = entry.get("pages")
        if not isinstance(pages, list) or not pages:
            raise SystemExit(f"{path.relative_to(ROOT)}: entry has no pages")
        for page in pages:
            if page.get("type") == "patchouli:spotlight":
                item = page.get("item", "")
                if item.startswith("sleepdebt:"):
                    item_id = item.split(":", 1)[1]
                    if item_id not in registered:
                        raise SystemExit(f"{path.relative_to(ROOT)}: unregistered spotlight item {item}")
                    if not (MODEL_ROOT / f"{item_id}.json").is_file():
                        raise SystemExit(f"{path.relative_to(ROOT)}: missing item model for {item}")
                    spotlights.add(item)
            if page.get("type") == "patchouli:crafting":
                recipe = page.get("recipe", "")
                if recipe.startswith("sleepdebt:"):
                    recipe_id = recipe.split(":", 1)[1]
                    if not (RECIPE_ROOT / f"{recipe_id}.json").is_file():
                        raise SystemExit(f"{path.relative_to(ROOT)}: missing recipe {recipe}")
                    recipe_refs.add(recipe)
if locale_sets["en_us"] != locale_sets["ru_ru"]:
    raise SystemExit("English and Russian book categories/entries do not match")
required = {
 "sleepdebt:field_guide", "sleepdebt:sleep_journal", "sleepdebt:coffee",
 "sleepdebt:strong_coffee", "sleepdebt:long_coffee", "sleepdebt:caramel_coffee",
 "sleepdebt:energy_drink", "sleepdebt:long_energy_drink", "sleepdebt:strong_energy_drink",
 "sleepdebt:warm_milk", "sleepdebt:herbal_tea", "sleepdebt:dream_tea", "sleepdebt:bitter_tonic",
 "sleepdebt:cocoa_biscuit", "sleepdebt:coffee_seeds", "sleepdebt:coffee_berries",
 "sleepdebt:roasted_coffee_beans", "sleepdebt:roasted_cocoa_beans", "sleepdebt:coffee_grounds",
 "sleepdebt:dried_herbs", "sleepdebt:coffee_machine", "sleepdebt:camp_bedroll",
 "sleepdebt:camp_awning", "sleepdebt:camp_lantern", "sleepdebt:incense_burner",
 "sleepdebt:incense_bundle", "sleepdebt:pillow", "sleepdebt:sleep_mask",
 "sleepdebt:herbal_poultice"
}
missing = required - spotlights
if missing:
    raise SystemExit("Missing real item previews: " + ", ".join(sorted(missing)))
print(f"Patchouli guide OK: {len(locale_sets['en_us'][0])} categories, "
      f"{len(locale_sets['en_us'][1])} entries per locale, "
      f"{len(spotlights)} real item previews, {len(recipe_refs)} linked recipes.")
