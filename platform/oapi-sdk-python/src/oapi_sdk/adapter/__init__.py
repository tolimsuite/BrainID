"""Framework adapter exports."""

from .asgi import BrainIDASGIMiddleware
from .http_server import BrainIDHTTPRequestHandler, make_http_handler
from .router import BrainIDRouter, route_request
from .wsgi import BrainIDWSGIMiddleware

BrainIDHTTPHandler = BrainIDHTTPRequestHandler

__all__ = [
    "BrainIDRouter",
    "route_request",
    "BrainIDWSGIMiddleware",
    "BrainIDASGIMiddleware",
    "BrainIDHTTPRequestHandler",
    "BrainIDHTTPHandler",
    "make_http_handler",
]
