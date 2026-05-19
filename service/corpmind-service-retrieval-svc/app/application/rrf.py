"""Reciprocal Rank Fusion（RRF）融合算法。"""

from app.contracts.schemas import RetrievalChunk


def reciprocal_rank_fusion(
    vector_results: list[RetrievalChunk],
    keyword_results: list[RetrievalChunk],
    *,
    k: int = 60,
) -> list[RetrievalChunk]:
    """将向量榜与关键词榜按 RRF 公式合并为单一排序列表。

    Args:
        vector_results: 向量检索有序结果。
        keyword_results: 关键词检索有序结果。
        k: RRF 平滑常数，默认 60。

    Returns:
        按 ``fusion_score`` / ``final_score`` 降序排列的块列表。
    """
    merged: dict[str, RetrievalChunk] = {}
    scores: dict[str, float] = {}

    for rank, chunk in enumerate(vector_results, start=1):
        merged[chunk.chunk_id] = chunk
        scores[chunk.chunk_id] = scores.get(chunk.chunk_id, 0.0) + (1.0 / (k + rank))

    for rank, chunk in enumerate(keyword_results, start=1):
        if chunk.chunk_id not in merged:
            merged[chunk.chunk_id] = chunk
        else:
            current = merged[chunk.chunk_id]
            current.bm25_score = chunk.bm25_score
        scores[chunk.chunk_id] = scores.get(chunk.chunk_id, 0.0) + (1.0 / (k + rank))

    fused = []
    for chunk_id, chunk in merged.items():
        chunk.fusion_score = round(scores[chunk_id], 6)
        chunk.final_score = chunk.fusion_score
        fused.append(chunk)

    fused.sort(key=lambda item: item.final_score, reverse=True)
    return fused
