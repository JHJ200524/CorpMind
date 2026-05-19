"""进程级日志初始化。"""

import logging


def configure_logging(level: str) -> None:
    """配置根 Logger 格式与级别。"""
    logging.basicConfig(
        level=level.upper(),
        format="%(asctime)s %(levelname)s %(name)s %(message)s",
    )
