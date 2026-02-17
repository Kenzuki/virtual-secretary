FROM python:3.12-slim

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY server.py .

VOLUME /app/models

EXPOSE 10200

CMD ["gunicorn", "--bind", "0.0.0.0:10200", "--workers", "2", "--timeout", "120", "server:app"]
