"""Xingchi CLI provider for the quiz server."""

import os
import shutil
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory

from quiz_validation import parse_result


XINGCHI_URL = "https://api.xingchiapi.com"
XINGCHI_CLI_MODEL = "gpt-6.1-sol"


def call_xingchi_cli(model, prompt, stage, timeout):
    executable = shutil.which("codex.exe") if os.name == "nt" else shutil.which("codex")
    if not executable:
        raise RuntimeError("Không tìm thấy Codex CLI trong PATH.")

    with TemporaryDirectory(prefix="bookquest-cli-") as temp_dir:
        output = Path(temp_dir) / "answer.txt"
        provider = ('model_providers.xingchi={name="Xingchi", wire_api="responses", '
                    f'base_url="{XINGCHI_URL}/v1", env_key="XINGCHI_API_KEY"' + '}')
        args = [executable, "-a", "never", "exec", "--ignore-user-config", "-p", "xingchi",
                "-c", 'model_provider="xingchi"', "-c", provider,
                "-c", 'web_search="disabled"', "-c", 'shell_environment_policy.inherit="none"',
                "--disable", "shell_tool", "--disable", "unified_exec", "-s", "read-only",
                "--ephemeral", "--skip-git-repo-check", "-C", temp_dir, "--json", "-o", str(output),
                "-m", model, "-"]
        result = subprocess.run(args, input=prompt, capture_output=True, cwd=temp_dir,
                                encoding="utf-8", errors="replace", timeout=timeout)
        if result.returncode or not output.is_file():
            # The CLI can print upstream request details on failure. Report only known markers.
            diagnostic = result.stdout + result.stderr
            markers = ("client_not_allowed", "401 Unauthorized", "403 Forbidden", "429 Too Many Requests")
            reason = next((marker for marker in markers if marker.lower() in diagnostic.lower()), None)
            raise RuntimeError(f"Codex CLI lượt {stage} dừng (mã {result.returncode})."
                               + (f" {reason}." if reason else " Kiểm tra profile xingchi và thử CLI trực tiếp."))
        content = output.read_text(encoding="utf-8")

    key = os.environ["XINGCHI_API_KEY"].strip()
    return parse_result(content.replace(key, "[REDACTED]"))
