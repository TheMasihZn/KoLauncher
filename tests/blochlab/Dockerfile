# Run the blochLab tests anywhere (e.g. the Zorin laptop):
#   docker build -t blochlab-tests -f tests/blochlab/Dockerfile .
#   docker run --rm blochlab-tests
FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends nodejs && rm -rf /var/lib/apt/lists/*
RUN pip install --no-cache-dir qiskit qiskit-aer pytest numpy
WORKDIR /lab
COPY docs/blochLab.html docs/blochLab.html
COPY tests/blochlab tests/blochlab
CMD ["python", "-m", "pytest", "-q", "tests/blochlab"]
