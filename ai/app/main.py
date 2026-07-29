from fastapi import FastAPI

app = FastAPI(title="DataMe AI")


@app.get("/health")
def health():
    return {"status": "ok"}