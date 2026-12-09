# blochLab export tests (qiskit + Aer). Build from the repo root:
#   docker build -t blochlab-tests -f tests/Dockerfile .
#   docker run --rm blochlab-tests
FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends nodejs && rm -rf /var/lib/apt/lists/*
RUN pip install --no-cache-dir qiskit qiskit-aer pytest
WORKDIR /repo
COPY docs ./docs
COPY tests ./tests
CMD ["pytest", "-q", "tests"]
