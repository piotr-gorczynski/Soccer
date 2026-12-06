"""Small fixture checks for resource merging and audit false positives."""
import importlib.util
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('audit', Path(__file__).with_name('audit-android-translations.py'))
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)


class AuditTest(unittest.TestCase):
    def test_multiple_files_overlay_missing_and_numeric(self):
        with tempfile.TemporaryDirectory() as temp:
            old_root, old_src = audit.ROOT, audit.SRC
            audit.ROOT = Path(temp)
            audit.SRC = Path(temp) / 'src'
            try:
                manager = audit.SRC / 'main/java/piotr_gorczynski/soccer2/LanguageManager.java'
                manager.parent.mkdir(parents=True)
                manager.write_text('LANGUAGE_NAME_RES_IDS.put("en", 1); LANGUAGE_NAME_RES_IDS.put("pl", 2);', encoding='utf-8')
                fixtures = {
                    'main/res/values/strings.xml': '<resources><string name="a">Hello</string><string name="skip" translatable="false">ID</string><string-array name="numbers"><item>3</item></string-array></resources>',
                    'main/res/values/extra.xml': '<resources><string name="b">Missing elsewhere</string></resources>',
                    'main/res/values-pl/strings.xml': '<resources><string name="a">Cześć</string></resources>',
                    'bangladesh/res/values/strings.xml': '<resources><string name="a">BD hello</string></resources>',
                    'bangladesh/res/values-pl/extra.xml': '<resources><string name="b">Jest tłumaczenie</string></resources>',
                }
                for relative, content in fixtures.items():
                    path = audit.SRC / relative
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text(content, encoding='utf-8')
                result = audit.audit()
                self.assertEqual([r['key'] for r in result['flavors']['global']['missing']], ['string/b'])
                self.assertEqual(result['flavors']['bangladesh']['missing'], [])
                self.assertEqual(audit.resources('bangladesh')['string/a']['text'], 'BD hello')
                self.assertEqual(len(result['flavors']['global']['nonlinguistic_fallback']), 1)
            finally:
                audit.ROOT, audit.SRC = old_root, old_src


if __name__ == '__main__':
    unittest.main()
