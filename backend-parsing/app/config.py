from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    service_token: str = "dev-internal-token"
    google_vision_credentials: str = ""
    log_level: str = "INFO"

    # LLM Fallback Parser (Tier 1-A)
    llm_api_key: str = ""
    llm_provider: str = "anthropic"           # anthropic | openai
    llm_model: str = "claude-haiku-4-5-20251001"
    llm_fallback_enabled: bool = False        # False by default — opt-in

    model_config = SettingsConfigDict(env_file=".env", case_sensitive=False)


settings = Settings()
