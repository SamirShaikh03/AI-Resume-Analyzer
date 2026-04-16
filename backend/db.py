from flask_migrate import Migrate
from flask_sqlalchemy import SQLAlchemy

# Shared extension instances imported by app/models.
db = SQLAlchemy()
migrate = Migrate()

