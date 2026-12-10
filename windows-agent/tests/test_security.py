import tempfile
import unittest
from pathlib import Path

from nova_agent.security import is_safe_web_url, token_matches
from nova_agent.server import resolve_workspace_path


class SecurityTests(unittest.TestCase):
    def test_token_comparison(self):
        self.assertTrue(token_matches("secret", "secret"))
        self.assertFalse(token_matches("secret", "wrong"))
        self.assertFalse(token_matches("secret", None))

    def test_web_url_scheme(self):
        self.assertTrue(is_safe_web_url("https://example.com"))
        self.assertTrue(is_safe_web_url("http://192.168.1.20:8765"))
        self.assertFalse(is_safe_web_url("file:///etc/passwd"))
        self.assertFalse(is_safe_web_url("javascript:alert(1)"))

    def test_workspace_path_rejects_traversal(self):
        from unittest.mock import patch
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "workspace"
            root.mkdir()
            with patch("nova_agent.server.WORKSPACE", root):
                self.assertEqual(resolve_workspace_path("."), root)
                with self.assertRaises(ValueError):
                    resolve_workspace_path("../outside")


if __name__ == "__main__":
    unittest.main()
