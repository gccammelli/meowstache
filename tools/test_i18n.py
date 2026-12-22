import pathlib, sys, unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import i18n


class DoneTest(unittest.TestCase):
    """An entry counts as translated only if the app can use it (I18n.parse)."""

    def test_plain_text(self):
        self.assertTrue(i18n.done("Tout effacer", "fr", False))
        for value in (None, "", "   ", 3, {"one": "a", "other": "b"}):
            self.assertFalse(i18n.done(value, "fr", False), value)

    def test_plural_needs_every_category_of_the_language(self):
        forms = {"one": "{0} visite", "many": "{0} de visites", "other": "{0} visites"}
        self.assertTrue(i18n.done(forms, "fr", True))
        self.assertFalse(i18n.done({**forms, "many": " "}, "fr", True))
        self.assertFalse(i18n.done({"one": "a", "other": "b"}, "fr", True))
        self.assertFalse(i18n.done("{0} visites", "fr", True))
        self.assertTrue(i18n.done({"other": "x"}, "ja", True))


if __name__ == "__main__":
    unittest.main()
