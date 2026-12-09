# blochLab tests (ORCHESTRATION.record.md P2).
#   docker build -t blochlab-tests tests/blochlab
#   docker run --rm -v "$PWD:/repo" blochlab-tests      (from the repository root)
FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends nodejs && rm -rf /var/lib/apt/lists/*
COPY requirements.txt /tmp/requirements.txt
RUN pip install --no-cache-dir -r /tmp/requirements.txt
WORKDIR /repo
CMD ["tests/blochlab/run.sh"]
