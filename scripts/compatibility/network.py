"""Stands in for the internet on 127.0.0.1: two STUN servers, and an https tunnel to the server behind a proxy.

The proxy is needed because port 443 cannot be opened without privileges. udpshim.c gives the packets of the server and
of the client different global addresses.
"""

import shutil
import socket
import ssl
import struct
import subprocess
import threading
from pathlib import Path

HOST = "sug.example.com"
SERVER_ADDRESS, CLIENT_ADDRESS = "1.2.3.4", "5.6.7.8"
STUN_PORTS = (3478, 3479)
SUG_PORT, HTTP_PORT, PROXY_PORT = 8080, 8081, 8443
PASSWORD = "changeit"
COOKIE = 0x2112A442


def prepare(directory: Path, java):
    """Create the shim, and a certificate that only the client of the check trusts."""
    shutil.rmtree(directory, ignore_errors=True)
    directory.mkdir(parents=True)
    constants = {"SERVER_ADDRESS": f'"{SERVER_ADDRESS}"', "CLIENT_ADDRESS": f'"{CLIENT_ADDRESS}"', "SUG_PORT": SUG_PORT,
                 "STUN_PORT_1": STUN_PORTS[0], "STUN_PORT_2": STUN_PORTS[1]}
    _run("gcc", "-shared", "-fPIC", *(f"-D{name}={value}" for name, value in constants.items()),
         "-o", directory / "udpshim.so", Path(__file__).with_name("udpshim.c"))
    key, certificate = directory / "key.pem", directory / "certificate.pem"
    _run("openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-subj", f"/CN={HOST}",
         "-addext", f"subjectAltName=DNS:{HOST}", "-keyout", key, "-out", certificate)
    _run(Path(java).with_name("keytool"), "-importcert", "-noprompt", "-file", certificate,
         "-keystore", directory / "trusted.jks", "-storetype", "JKS", "-storepass", PASSWORD)
    (directory / "hosts").write_text(f"127.0.0.1 localhost {HOST}\n")


def _run(*command):
    subprocess.run([str(part) for part in command], check=True, capture_output=True)


def java_options(directory, libraries):
    """Return the options that make the client use the proxy and trust the certificate.

    Some versions of Forge look for the libraries in the directory of the client if nothing else is set.
    """
    return (f"-Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort={PROXY_PORT} "
            f"-Djavax.net.ssl.trustStore={directory}/trusted.jks -Djavax.net.ssl.trustStorePassword={PASSWORD} "
            f"-DlibraryDirectory={libraries}")


class Network:
    """Runs in threads that end with the process."""

    def __init__(self, directory: Path, log):
        self.log = log
        self.requested = threading.Event()
        self.answered = threading.Event()
        self._tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        self._tls.load_cert_chain(directory / "certificate.pem", directory / "key.pem")

    def start(self):
        for port in STUN_PORTS:
            listener = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            listener.bind(("127.0.0.1", port))
            _start(_answer_stun, listener)
        _start(self._accept, socket.create_server(("127.0.0.1", PROXY_PORT)))

    def _accept(self, listener):
        while True:
            _start(self._serve, listener.accept()[0])

    def _serve(self, client):
        try:
            with client:
                self._tunnel(client)
        except OSError as error:
            self.log(f"The tunnel failed: {error}")

    def _tunnel(self, client):
        host = _read_head(client).split()[1].decode()
        if host != f"{HOST}:443":
            client.sendall(b"HTTP/1.1 502 Bad Gateway\r\n\r\n")
            return
        client.sendall(b"HTTP/1.1 200 OK\r\n\r\n")
        with self._tls.wrap_socket(client, server_side=True) as secure:
            with socket.create_connection(("127.0.0.1", HTTP_PORT)) as server:
                _start(self._copy, secure, server, self._see_request)
                self._copy(server, secure, self._see_answer)

    def _copy(self, source, target, see):
        seen = b""
        try:
            while data := source.recv(65536):
                seen += data
                see(seen)
                target.sendall(data)
            target.shutdown(socket.SHUT_WR)
        except OSError:
            pass

    def _see_request(self, content):
        if content.startswith(b"GET /serverinfo ") and not self.requested.is_set():
            self.log("The client asked for serverinfo over https")
            self.requested.set()

    def _see_answer(self, content):
        if b'"status"' in content and not self.answered.is_set():
            self.log("The server answered serverinfo with its status")
            self.answered.set()


def _start(target, *arguments):
    threading.Thread(target=target, args=arguments, daemon=True).start()


def _read_head(connection):
    head = b""
    while not head.endswith(b"\r\n\r\n"):
        data = connection.recv(1)
        if not data:
            raise OSError("closed before the end of the request")
        head += data
    return head


def _answer_stun(listener):
    """Answer each request with the global address of its sender (RFC 8489, XOR-MAPPED-ADDRESS)."""
    while True:
        request, sender = listener.recvfrom(2048)
        address = SERVER_ADDRESS if sender[1] == SUG_PORT else CLIENT_ADDRESS
        ip = struct.unpack("!I", socket.inet_aton(address))[0]
        attribute = struct.pack("!HHBBHI", 0x0020, 8, 0, 1, sender[1] ^ (COOKIE >> 16), ip ^ COOKIE)
        listener.sendto(struct.pack("!HH", 0x0101, len(attribute)) + request[4:20] + attribute, sender)
