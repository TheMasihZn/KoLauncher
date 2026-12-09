# Runs both blochLab tests. From the repo root:
#   docker build -t blochlab-tests -f tests/blochlab/Dockerfile .
#   docker run --rm blochlab-tests
FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends nodejs && rm -rf /var/lib/apt/lists/* \
 && pip install --no-cache-dir qiskit qiskit-aer
WORKDIR /repo
COPY docs/blochLab.html docs/blochLab.html
COPY tests/blochlab tests/blochlab
CMD node tests/blochlab/test_rond.mjs && python tests/blochlab/test_qasm.py
