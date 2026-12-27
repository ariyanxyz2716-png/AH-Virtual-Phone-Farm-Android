from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="AHVPF_", env_file=".env", extra="ignore")

    host: str = "127.0.0.1"
    port: int = 8000
    api_token: str = ""
    database_url: str = "sqlite:///./ahvpf.db"
    mock_device_count: int = Field(20, ge=1, le=20)
    max_active_devices: int = Field(2, ge=1, le=20)
    auto_start_devices: int = Field(2, ge=0, le=20)
    transition_seconds: float = Field(2.0, ge=0)
    tick_seconds: float = Field(0.5, gt=0)
    log_level: str = "INFO"
    log_retention_days: int = Field(30, ge=1, le=365)
