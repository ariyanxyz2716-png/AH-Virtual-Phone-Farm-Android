from alembic import context
from sqlalchemy import create_engine

from app.db.models import Base, UTCDateTime

config = context.config
url = config.get_main_option("sqlalchemy.url")
if not url:
    from app.core.config import Settings
    url = Settings().database_url


def render_item(kind, obj, autogen_context):
    if kind == "type" and isinstance(obj, UTCDateTime):
        return "sa.DateTime(timezone=True)"
    return False


engine = create_engine(url)
with engine.connect() as connection:
    context.configure(connection=connection, target_metadata=Base.metadata,
                      render_item=render_item, render_as_batch=True)
    with context.begin_transaction():
        context.run_migrations()
engine.dispose()
