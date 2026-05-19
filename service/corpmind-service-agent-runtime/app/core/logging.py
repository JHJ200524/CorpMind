"""进程级日志初始化（标准库 ``logging``）。"""

import logging


def configure_logging(level: str) -> None:
    """配置根 Logger 格式与级别（在 ``main`` 模块导入早期调用一次即可）。"""
    logging.basicConfig(
        level=level.upper(),
        format="%(asctime)s %(levelname)s %(name)s %(message)s",
    )
