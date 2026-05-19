"""文档解析：MinIO 拉取与文本抽取。"""

from __future__ import annotations

from io import BytesIO
from urllib.parse import urlparse

from app.contracts.messages import IngestionTaskMessage
from app.domain.ports import Parser
from app.infrastructure.defaults import UnsupportedDocumentError


TEXT_TYPES = {"txt", "md", "markdown", "csv", "json", "log", "xml", "yaml", "yml"}


class MinioDocumentParser(Parser):
    def __init__(
        self,
        *,
        endpoint: str,
        access_key: str,
        secret_key: str,
        bucket: str,
        max_bytes: int,
    ) -> None:
        try:
            from minio import Minio
        except ImportError as exc:  # pragma: no cover - depends on runtime extras.
            raise RuntimeError("minio package is required for INGESTION_PARSER_BACKEND=minio") from exc

        parsed = urlparse(endpoint)
        secure = parsed.scheme == "https"
        netloc = parsed.netloc or parsed.path
        self._client = Minio(netloc, access_key=access_key, secret_key=secret_key, secure=secure)
        self._bucket = bucket
        self._max_bytes = max_bytes

    def parse(self, message: IngestionTaskMessage) -> str:
        data = self._read_object(message.object_key)
        document_type = message.document_type.lower().lstrip(".")
        if document_type in TEXT_TYPES:
            return _decode_text(data)
        if document_type == "pdf":
            return _parse_pdf(data)
        if document_type == "docx":
            return _parse_docx(data)
        raise UnsupportedDocumentError(f"unsupported document type: {message.document_type}")

    def _read_object(self, object_key: str) -> bytes:
        response = self._client.get_object(self._bucket, object_key)
        try:
            data = response.read(self._max_bytes + 1)
        finally:
            response.close()
            response.release_conn()
        if len(data) > self._max_bytes:
            raise UnsupportedDocumentError(f"document exceeds max parse size: {self._max_bytes} bytes")
        return data


def _decode_text(data: bytes) -> str:
    for encoding in ("utf-8", "utf-8-sig", "gb18030"):
        try:
            return data.decode(encoding)
        except UnicodeDecodeError:
            continue
    return data.decode("utf-8", errors="ignore")


def _parse_pdf(data: bytes) -> str:
    try:
        from pypdf import PdfReader
    except ImportError as exc:  # pragma: no cover - depends on runtime extras.
        raise UnsupportedDocumentError("pypdf package is required to parse pdf documents") from exc

    reader = PdfReader(BytesIO(data))
    pages = [page.extract_text() or "" for page in reader.pages]
    text = "\n".join(page.strip() for page in pages if page.strip())
    if not text:
        raise UnsupportedDocumentError("pdf document contains no extractable text")
    return text


def _parse_docx(data: bytes) -> str:
    try:
        from docx import Document
    except ImportError as exc:  # pragma: no cover - depends on runtime extras.
        raise UnsupportedDocumentError("python-docx package is required to parse docx documents") from exc

    document = Document(BytesIO(data))
    paragraphs = [paragraph.text.strip() for paragraph in document.paragraphs if paragraph.text.strip()]
    if not paragraphs:
        raise UnsupportedDocumentError("docx document contains no extractable text")
    return "\n".join(paragraphs)
