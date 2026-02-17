import logging
import os
import struct
import subprocess
from pathlib import Path
from urllib.request import urlretrieve

from flask import Flask, Response, jsonify, request

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

app = Flask(__name__)

MODELS_DIR = Path(os.environ.get("PIPER_MODELS_DIR", "/app/models"))
DEFAULT_VOICE = os.environ.get("PIPER_DEFAULT_VOICE", "pl_PL-darkman-medium")
HF_BASE_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0"


def _parse_voice_id(voice_id: str) -> tuple[str, str, str]:
    """Parse voice_id like 'pl_PL-darkman-medium' into (lang, name_part, quality)."""
    last_dash = voice_id.rfind("-")
    name_part = voice_id[:last_dash]
    quality = voice_id[last_dash + 1 :]
    lang = name_part.split("_")[0]
    return lang, name_part, quality


def _download_model(voice_id: str) -> Path:
    """Download voice model from HuggingFace if not present locally."""
    model_path = MODELS_DIR / f"{voice_id}.onnx"
    config_path = MODELS_DIR / f"{voice_id}.onnx.json"

    if model_path.exists() and config_path.exists():
        return model_path

    MODELS_DIR.mkdir(parents=True, exist_ok=True)

    lang, name_part, quality = _parse_voice_id(voice_id)
    base = f"{HF_BASE_URL}/{lang}/{name_part}/{quality}/{voice_id}"

    for suffix, dest in [(".onnx", model_path), (".onnx.json", config_path)]:
        url = f"{base}{suffix}"
        logger.info("Downloading %s -> %s", url, dest)
        urlretrieve(url, dest)
        logger.info("Downloaded %s (%d bytes)", dest.name, dest.stat().st_size)

    return model_path


def _ensure_model(voice_id: str) -> Path:
    """Ensure model is downloaded, return path to .onnx file."""
    return _download_model(voice_id)


@app.route("/api/tts", methods=["POST"])
def synthesize():
    voice_id = request.args.get("voice", DEFAULT_VOICE)
    text = request.get_data(as_text=True)

    if not text or not text.strip():
        return jsonify({"error": "No text provided"}), 400

    try:
        model_path = _ensure_model(voice_id)
    except Exception:
        logger.exception("Failed to download model: %s", voice_id)
        return jsonify({"error": f"Failed to download model: {voice_id}"}), 500

    try:
        result = subprocess.run(
            ["piper", "--model", str(model_path), "--output-raw"],
            input=text.encode("utf-8"),
            capture_output=True,
            timeout=30,
        )

        if result.returncode != 0:
            stderr = result.stderr.decode(errors="replace")
            logger.error("Piper CLI failed (exit %d): %s", result.returncode, stderr)
            return jsonify({"error": "Synthesis failed"}), 500

        raw_pcm = result.stdout
        if not raw_pcm:
            logger.error("Piper CLI produced no audio for text: %s", text[:100])
            return jsonify({"error": "No audio produced"}), 500

        logger.info("Synthesized %d bytes of raw PCM for voice %s", len(raw_pcm), voice_id)

        # Wrap raw PCM (16-bit mono) in WAV header
        sample_rate = 22050
        bits_per_sample = 16
        num_channels = 1
        data_size = len(raw_pcm)
        byte_rate = sample_rate * num_channels * bits_per_sample // 8
        block_align = num_channels * bits_per_sample // 8

        wav_header = struct.pack(
            "<4sI4s4sIHHIIHH4sI",
            b"RIFF",
            36 + data_size,
            b"WAVE",
            b"fmt ",
            16,
            1,  # PCM format
            num_channels,
            sample_rate,
            byte_rate,
            block_align,
            bits_per_sample,
            b"data",
            data_size,
        )

        return Response(wav_header + raw_pcm, mimetype="audio/wav")
    except subprocess.TimeoutExpired:
        logger.error("Piper CLI timed out for voice %s", voice_id)
        return jsonify({"error": "Synthesis timed out"}), 500
    except Exception:
        logger.exception("Synthesis failed for voice %s", voice_id)
        return jsonify({"error": "Synthesis failed"}), 500


@app.route("/health")
def health():
    return jsonify({"status": "ok"})


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=10200)
