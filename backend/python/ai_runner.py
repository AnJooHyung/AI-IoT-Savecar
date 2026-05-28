from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
import unicodedata


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Run Savecar local AI anomaly model.")
    parser.add_argument("--ai-package-dir", required=True)
    parser.add_argument("--model-path", required=True)
    parser.add_argument("--server", action="store_true")
    return parser.parse_args()


def _canonicalize_column(name: str) -> str:
    normalized = unicodedata.normalize("NFKD", name)
    return "".join(ch.lower() for ch in normalized if ch.isalnum())


def _normalize_window_columns(
    window: list[dict[str, object]],
    expected_columns: list[str],
) -> list[dict[str, object]]:
    normalized_window: list[dict[str, object]] = []
    expected_aliases = {_canonicalize_column(column): column for column in expected_columns}

    for row in window:
        if not isinstance(row, dict):
            normalized_window.append(row)
            continue

        completed = {column: None for column in expected_columns}
        canonical_values: dict[str, object] = {}
        for key, value in row.items():
            canonical_key = _canonicalize_column(str(key))
            if canonical_key and canonical_key not in canonical_values:
                canonical_values[canonical_key] = value
            if str(key) in completed:
                completed[str(key)] = value

        for canonical_key, expected_column in expected_aliases.items():
            if completed[expected_column] is None and canonical_key in canonical_values:
                completed[expected_column] = canonical_values[canonical_key]

        normalized_window.append(completed)

    return normalized_window


def main() -> int:
    args = parse_args()
    ai_package_dir = Path(args.ai_package_dir).resolve()
    sys.path.insert(0, str(ai_package_dir.parent))

    from AI import get_predictor

    predictor = get_predictor(model_path=Path(args.model_path).resolve())
    if args.server:
        json.dump({"status": "ready"}, sys.stdout, ensure_ascii=False)
        sys.stdout.write("\n")
        sys.stdout.flush()

        for line in sys.stdin:
            if not line.strip():
                continue
            try:
                payload = json.loads(line)
                window = payload["window"] if isinstance(payload, dict) and "window" in payload else payload
                if isinstance(window, list):
                    window = _normalize_window_columns(window, predictor.feature_cols)
                result = predictor.predict_window(window)
                json.dump(result.to_dict(), sys.stdout, ensure_ascii=False)
                sys.stdout.write("\n")
                sys.stdout.flush()
            except Exception as exc:  # pragma: no cover - defensive protocol guard
                json.dump({"error": str(exc)}, sys.stdout, ensure_ascii=False)
                sys.stdout.write("\n")
                sys.stdout.flush()
        return 0

    payload = json.load(sys.stdin)
    window = payload["window"] if isinstance(payload, dict) and "window" in payload else payload
    if isinstance(window, list):
        window = _normalize_window_columns(window, predictor.feature_cols)
    result = predictor.predict_window(window)
    json.dump(result.to_dict(), sys.stdout, ensure_ascii=False)
    sys.stdout.write("\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
