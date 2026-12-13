"""Local-space transforms and instanced geometry for the Phaze film. Y is up."""
from math import sin, cos, radians, tan
from functools import lru_cache
import numpy as np


def ramp(a, b, f):
    return max(0., min(1., (f - a) / (b - a)))


def smooth(a, b, f):
    u = ramp(a, b, f)
    return u * u * (3 - 2 * u)


def out(a, b, f):
    return 1 - (1 - ramp(a, b, f)) ** 3


def mix(a, b, u):
    return a + (b - a) * u


def norm(v):
    return v / np.linalg.norm(v)


def camera(eye, target, fov, aspect, roll=0):
    z = norm(np.subtract(eye, target))
    x = norm(np.cross([0, 1, 0], z))
    y = np.cross(z, x)
    x, y = x*cos(roll)+y*sin(roll), y*cos(roll)-x*sin(roll)
    view = np.eye(4)
    view[:3, :3] = [x, y, z]
    view[:3, 3] = -view[:3, :3] @ eye
    cot = 1 / tan(radians(fov) / 2)
    near, far = .025, 420
    projection = np.array([[cot/aspect, 0, 0, 0], [0, cot, 0, 0], [0, 0, -(far+near)/(far-near), -2*far*near/(far-near)], [0, 0, -1, 0]])
    return projection @ view


def pose(x=0, y=0, z=0, *, rx=0, ry=0, rz=0):
    a, b = cos(rx), sin(rx)
    c, d = cos(ry), sin(ry)
    e, f = cos(rz), sin(rz)
    return np.array([[c*e+d*b*f, d*b*e-c*f, d*a, x], [a*f, a*e, -b, y],
                     [c*b*f-d*e, c*b*e+d*f, c*a, z], [0, 0, 0, 1.]])


@lru_cache(None)
def rgb(hex_code):
    return np.frombuffer(bytes.fromhex(hex_code), np.uint8) / 255.


def cube_vertices():
    vertices = []
    for i in range(3):
        for side in [-1, 1]:
            normal = np.roll([side, 0, 0], i)
            for u, v in [(-1, -1), (1, -1), (1, 1), (-1, -1), (1, 1), (-1, 1)]:
                vertices.append([*np.roll([side, u*side, v], i), *normal])
    return np.array(vertices, 'f4')


class Boxes:
    def __init__(self):
        self.items = []
        self.foreground = 0
        self.red = 0

    def add(self, x, y, z, w, h, d, color, glow=0, parent=None, kind=0):
        m = (parent @ pose(x, y, z)) if parent is not None else pose(x, y, z)
        c = rgb(color) if isinstance(color, str) else color
        self.items.append((*m[:3, 0], *m[:3, 1], *m[:3, 2], *m[:3, 3], w/2, h/2, d/2, *c, glow, self.foreground, self.red, kind))

    def data(self):
        return np.array(self.items, 'f4').reshape(-1, 22)
