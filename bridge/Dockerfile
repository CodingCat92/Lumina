FROM python:3.13-slim
WORKDIR /app
COPY --chmod=0444 server.py .
USER 65532:65532
ENV BRIDGE_BIND=0.0.0.0
EXPOSE 8000
CMD ["python", "-IB", "server.py"]
