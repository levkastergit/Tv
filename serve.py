"""Сервер обновлений для «Русского ТВ»: раздаёт список каналов, логотипы и APK из папки server."""
import functools
import http.server
import os
import sys

# Для проверки можно запустить отдельный сервер: python serve.py <порт> <папка>
PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 40100
DIRECTORY = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "server")


class Handler(http.server.SimpleHTTPRequestHandler):
    # HTTP/1.1: соединение закрывает телевизор, дочитав файл, — иначе хвост файла может потеряться
    protocol_version = "HTTP/1.1"
    # Простаивающее соединение закрываем через минуту
    timeout = 60

    def list_directory(self, path):
        # Не показываем содержимое папки — только файлы по точному имени
        self.send_error(404)
        return None


http.server.ThreadingHTTPServer(("0.0.0.0", PORT), functools.partial(Handler, directory=DIRECTORY)).serve_forever()
