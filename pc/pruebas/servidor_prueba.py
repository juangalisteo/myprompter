"""Solo la conexión, sin ventana y con un código fijo: para probar la app en el móvil virtual."""
import sys
import threading
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "APP"))
from servidor import Ajustes, Conexion

raiz = Path(sys.argv[1])
conexion = Conexion(raiz, Ajustes(raiz / "ajustes.json"))
conexion.codigo = sys.argv[2]
conexion.arrancar()
print("En marcha", conexion.puerto, flush=True)
threading.Event().wait()
