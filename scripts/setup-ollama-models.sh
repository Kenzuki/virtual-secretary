#!/bin/bash
set -e

echo "======================================"
echo "Ollama Embedding Models Setup"
echo "======================================"
echo ""

# Wait for Ollama to be ready
echo "Waiting for Ollama to be ready..."
MAX_ATTEMPTS=30
ATTEMPT=0

until curl -s http://localhost:11434/api/tags > /dev/null 2>&1; do
    ATTEMPT=$((ATTEMPT + 1))
    if [ $ATTEMPT -ge $MAX_ATTEMPTS ]; then
        echo "ERROR: Ollama failed to start after $MAX_ATTEMPTS attempts"
        exit 1
    fi
    echo "  Attempt $ATTEMPT/$MAX_ATTEMPTS..."
    sleep 2
done

echo "✓ Ollama is ready!"
echo ""

# Pull embedding models
echo "Pulling embedding models..."
echo "This may take several minutes depending on your internet connection."
echo ""

# Model 1: mxbai-embed-large (Recommended - 1024 dims, MTEB: 64.7)
echo "1/3 Pulling mxbai-embed-large (1024 dims, MTEB: 64.7)..."
docker exec virtual-secretary-ollama ollama pull mxbai-embed-large
echo "✓ mxbai-embed-large ready"
echo ""

# Model 2: nomic-embed-text (768 dims, MTEB: 62.4)
echo "2/3 Pulling nomic-embed-text (768 dims, MTEB: 62.4)..."
docker exec virtual-secretary-ollama ollama pull nomic-embed-text
echo "✓ nomic-embed-text ready"
echo ""

# Model 3: multilingual-e5-base (768 dims, multilingual support)
echo "3/3 Pulling multilingual-e5-base (768 dims, multilingual)..."
docker exec virtual-secretary-ollama ollama pull multilingual-e5-base
echo "✓ multilingual-e5-base ready"
echo ""

# Optional: all-minilm (384 dims, fast/small)
# Uncomment to install:
# echo "4/4 Pulling all-minilm (384 dims, fast/small)..."
# docker exec virtual-secretary-ollama ollama pull all-minilm
# echo "✓ all-minilm ready"
# echo ""

echo "======================================"
echo "Setup Complete!"
echo "======================================"
echo ""
echo "Available models:"
docker exec virtual-secretary-ollama ollama list
echo ""
echo "To use local embeddings, set environment variable:"
echo "  EMBEDDING_PROVIDER=LOCAL"
echo ""
echo "Default model: mxbai-embed-large (1024 dims)"
echo ""
echo "Available model options:"
echo "  - mxbai-embed-large (1024 dims, MTEB: 64.7) - Best quality"
echo "  - nomic-embed-text (768 dims, MTEB: 62.4) - Balanced"
echo "  - multilingual-e5-base (768 dims) - Multilingual support"
echo ""
echo "To change model, set:"
echo "  OLLAMA_EMBEDDING_MODEL=nomic-embed-text"
echo "  OLLAMA_EMBEDDING_DIMENSIONS=768"
echo ""
echo "For multilingual support:"
echo "  OLLAMA_EMBEDDING_MODEL=multilingual-e5-base"
echo "  OLLAMA_EMBEDDING_DIMENSIONS=768"
echo ""
