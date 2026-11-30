#include "animo.h"

#include <algorithm>
#include <cmath>
#include <fstream>
#include <iomanip>
#include <sstream>
#include <utility>

namespace animo {

namespace {

void fillBuffer(Buffer& buffer, uint8_t a, uint8_t r, uint8_t g, uint8_t b) {
    for (size_t i = 0; i < buffer.size(); i += 4) {
        buffer[i] = a;
        buffer[i + 1] = r;
        buffer[i + 2] = g;
        buffer[i + 3] = b;
    }
}

// Straight-alpha source-over blend. Destination layout is A,R,G,B.
void blendPixel(uint8_t* dst, uint8_t sr, uint8_t sg, uint8_t sb,
                uint8_t sa, float scale) {
    const float srcA = (sa / 255.f) * scale;
    if (srcA <= 0.f) return;
    const float dstA = dst[0] / 255.f;
    const float outA = srcA + dstA * (1.f - srcA);
    if (outA <= 0.f) {
        dst[0] = dst[1] = dst[2] = dst[3] = 0;
        return;
    }
    dst[1] = static_cast<uint8_t>((sr * srcA + dst[1] * dstA * (1.f - srcA)) / outA);
    dst[2] = static_cast<uint8_t>((sg * srcA + dst[2] * dstA * (1.f - srcA)) / outA);
    dst[3] = static_cast<uint8_t>((sb * srcA + dst[3] * dstA * (1.f - srcA)) / outA);
    dst[0] = static_cast<uint8_t>(outA * 255.f);
}

void blendBuffer(Buffer& dst, const Buffer& src, float opacity) {
    if (opacity <= 0.f) return;
    for (size_t i = 0; i < dst.size(); i += 4) {
        if (src[i] == 0) continue;
        blendPixel(dst.data() + i, src[i + 1], src[i + 2], src[i + 3], src[i], opacity);
    }
}

// Onion skin tint: opaque pixels are pushed toward a tint colour so that even
// black ink becomes visibly red/blue, while transparency is preserved.
void tintBuffer(Buffer& buffer, uint8_t tr, uint8_t tg, uint8_t tb) {
    for (size_t i = 0; i < buffer.size(); i += 4) {
        if (buffer[i] == 0) continue;
        buffer[i + 1] = static_cast<uint8_t>(buffer[i + 1] * 0.35f + tr * 0.65f);
        buffer[i + 2] = static_cast<uint8_t>(buffer[i + 2] * 0.35f + tg * 0.65f);
        buffer[i + 3] = static_cast<uint8_t>(buffer[i + 3] * 0.35f + tb * 0.65f);
    }
}

} // namespace

Engine::Engine(int width, int height)
    : doc_(),
      pixels_(static_cast<size_t>(width) * height * 4, 0),
      frameBuf_(static_cast<size_t>(width) * height * 4, 0),
      layerBuf_(static_cast<size_t>(width) * height * 4, 0) {
    doc_.width = width;
    doc_.height = height;
}

void Engine::clampIndices() {
    if (doc_.frames.empty()) doc_.frames.emplace_back();
    doc_.currentFrame = std::max(0, std::min(doc_.currentFrame,
                                             static_cast<int>(doc_.frames.size()) - 1));
    auto& layers = doc_.frames[doc_.currentFrame].layers;
    if (layers.empty()) layers.emplace_back();
    doc_.currentLayer = std::max(0, std::min(doc_.currentLayer,
                                             static_cast<int>(layers.size()) - 1));
}

void Engine::pushHistory() {
    undo_.push_back(doc_);
    if (undo_.size() > 40) undo_.erase(undo_.begin());
    redo_.clear();
}

void Engine::stampDisc(Buffer& out, float cx, float cy, float radius,
                       uint8_t r, uint8_t g, uint8_t b, uint8_t a,
                       bool eraser) {
    const int w = doc_.width;
    const int h = doc_.height;
    const int x0 = std::max(0, static_cast<int>(std::floor(cx - radius - 1.f)));
    const int x1 = std::min(w - 1, static_cast<int>(std::ceil(cx + radius + 1.f)));
    const int y0 = std::max(0, static_cast<int>(std::floor(cy - radius - 1.f)));
    const int y1 = std::min(h - 1, static_cast<int>(std::ceil(cy + radius + 1.f)));
    for (int y = y0; y <= y1; ++y) {
        for (int x = x0; x <= x1; ++x) {
            const float dx = (x + 0.5f) - cx;
            const float dy = (y + 0.5f) - cy;
            const float dist = std::sqrt(dx * dx + dy * dy);
            float coverage = radius - dist + 0.5f;
            if (coverage <= 0.f) continue;
            if (coverage > 1.f) coverage = 1.f;
            uint8_t* dst = out.data() + (static_cast<size_t>(y) * w + x) * 4;
            if (eraser) {
                dst[0] = static_cast<uint8_t>(dst[0] * (1.f - coverage));
            } else {
                blendPixel(dst, r, g, b, a, coverage);
            }
        }
    }
}

void Engine::rasterize(const Stroke& stroke, Buffer& out) {
    const float radius = std::max(0.75f, stroke.size * 0.5f);
    const float step = std::max(1.f, radius * 0.3f);
    for (size_t i = 0; i < stroke.points.size(); ++i) {
        const Point& p = stroke.points[i];
        stampDisc(out, p.x, p.y, radius, stroke.r, stroke.g, stroke.b, stroke.a,
                  stroke.eraser);
        if (i == 0) continue;
        const Point& q = stroke.points[i - 1];
        const float dx = p.x - q.x;
        const float dy = p.y - q.y;
        const float len = std::sqrt(dx * dx + dy * dy);
        const int steps = static_cast<int>(std::ceil(len / step));
        for (int k = 1; k < steps; ++k) {
            const float t = static_cast<float>(k) / steps;
            stampDisc(out, q.x + dx * t, q.y + dy * t, radius,
                      stroke.r, stroke.g, stroke.b, stroke.a, stroke.eraser);
        }
    }
}

void Engine::renderLayer(const Layer& layer, Buffer& out) {
    fillBuffer(out, 0, 0, 0, 0);
    for (const auto& stroke : layer.strokes) rasterize(stroke, out);
}

void Engine::renderFrame(const Frame& frame, Buffer& out) {
    fillBuffer(out, 0, 0, 0, 0);
    for (const auto& layer : frame.layers) {
        if (!layer.visible || layer.opacity <= 0.f) continue;
        renderLayer(layer, layerBuf_);
        blendBuffer(out, layerBuf_, layer.opacity);
    }
}

void Engine::render() {
    if (!dirty_) return;
    clampIndices();
    fillBuffer(pixels_, 255, 255, 255, 255);

    const int count = static_cast<int>(doc_.frames.size());
    const int current = doc_.currentFrame;

    if (doc_.onion && current > 0) {
        renderFrame(doc_.frames[current - 1], frameBuf_);
        tintBuffer(frameBuf_, 255, 80, 80);
        blendBuffer(pixels_, frameBuf_, doc_.onionOpacity);
    }
    if (doc_.onion && current + 1 < count) {
        renderFrame(doc_.frames[current + 1], frameBuf_);
        tintBuffer(frameBuf_, 90, 140, 255);
        blendBuffer(pixels_, frameBuf_, doc_.onionOpacity);
    }

    renderFrame(doc_.frames[current], frameBuf_);
    blendBuffer(pixels_, frameBuf_, 1.f);
    dirty_ = false;
}

void Engine::beginStroke(float x, float y, uint32_t argb, float size, bool eraser) {
    pushHistory();
    Stroke stroke;
    stroke.a = static_cast<uint8_t>((argb >> 24) & 0xFF);
    stroke.r = static_cast<uint8_t>((argb >> 16) & 0xFF);
    stroke.g = static_cast<uint8_t>((argb >> 8) & 0xFF);
    stroke.b = static_cast<uint8_t>(argb & 0xFF);
    stroke.size = std::max(1.f, size);
    stroke.eraser = eraser;
    if (stroke.a == 0) stroke.a = 255;
    clampIndices();
    stroke.points.push_back(Point{x, y, 1.f});
    doc_.frames[doc_.currentFrame].layers[doc_.currentLayer].strokes.push_back(std::move(stroke));
    drawing_ = true;
    dirty_ = true;
}

void Engine::moveStroke(float x, float y) {
    if (!drawing_) return;
    clampIndices();
    auto& strokes = doc_.frames[doc_.currentFrame].layers[doc_.currentLayer].strokes;
    if (strokes.empty()) return;
    strokes.back().points.push_back(Point{x, y, 1.f});
    dirty_ = true;
}

void Engine::endStroke() {
    drawing_ = false;
    dirty_ = true;
}

void Engine::cancelStroke() {
    if (drawing_) {
        auto& strokes = doc_.frames[doc_.currentFrame].layers[doc_.currentLayer].strokes;
        if (!strokes.empty()) strokes.pop_back();
    }
    drawing_ = false;
    dirty_ = true;
}

void Engine::addFrame() {
    pushHistory();
    doc_.frames.emplace_back();
    doc_.frames.back().layers.emplace_back();
    doc_.frames.back().layers[0].name = "Layer1";
    doc_.currentFrame = static_cast<int>(doc_.frames.size()) - 1;
    doc_.currentLayer = 0;
    dirty_ = true;
}

void Engine::duplicateFrame() {
    if (doc_.frames.empty()) return;
    pushHistory();
    doc_.frames.push_back(doc_.frames[doc_.currentFrame]);
    doc_.currentFrame = static_cast<int>(doc_.frames.size()) - 1;
    dirty_ = true;
}

void Engine::deleteFrame() {
    if (doc_.frames.size() <= 1) return;
    pushHistory();
    doc_.frames.erase(doc_.frames.begin() + doc_.currentFrame);
    clampIndices();
    dirty_ = true;
}

void Engine::setFrame(int index) {
    if (index < 0 || index >= static_cast<int>(doc_.frames.size())) return;
    doc_.currentFrame = index;
    clampIndices();
    dirty_ = true;
}

int Engine::layerCount() const {
    if (doc_.frames.empty()) return 0;
    return static_cast<int>(doc_.frames[doc_.currentFrame].layers.size());
}

bool Engine::layerVisible(int index) const {
    if (doc_.frames.empty()) return false;
    const auto& layers = doc_.frames[doc_.currentFrame].layers;
    if (index < 0 || index >= static_cast<int>(layers.size())) return false;
    return layers[index].visible;
}

float Engine::layerOpacity(int index) const {
    if (doc_.frames.empty()) return 1.f;
    const auto& layers = doc_.frames[doc_.currentFrame].layers;
    if (index < 0 || index >= static_cast<int>(layers.size())) return 1.f;
    return layers[index].opacity;
}

void Engine::addLayer() {
    pushHistory();
    clampIndices();
    auto& layers = doc_.frames[doc_.currentFrame].layers;
    Layer layer;
    layer.name = "Layer" + std::to_string(layers.size() + 1);
    layers.push_back(std::move(layer));
    doc_.currentLayer = static_cast<int>(layers.size()) - 1;
    dirty_ = true;
}

void Engine::deleteLayer() {
    clampIndices();
    auto& layers = doc_.frames[doc_.currentFrame].layers;
    if (layers.size() <= 1) return;
    pushHistory();
    layers.erase(layers.begin() + doc_.currentLayer);
    doc_.currentLayer = std::max(0, doc_.currentLayer - 1);
    dirty_ = true;
}

void Engine::setLayerVisible(int index, bool visible) {
    clampIndices();
    auto& layers = doc_.frames[doc_.currentFrame].layers;
    if (index < 0 || index >= static_cast<int>(layers.size())) return;
    pushHistory();
    layers[index].visible = visible;
    dirty_ = true;
}

void Engine::setLayerOpacity(int index, float opacity) {
    clampIndices();
    auto& layers = doc_.frames[doc_.currentFrame].layers;
    if (index < 0 || index >= static_cast<int>(layers.size())) return;
    pushHistory();
    layers[index].opacity = std::max(0.f, std::min(1.f, opacity));
    dirty_ = true;
}

void Engine::setLayer(int index) {
    clampIndices();
    if (index >= 0 && index < layerCount()) {
        doc_.currentLayer = index;
        dirty_ = true;
    }
}

void Engine::setOnion(bool enabled, float opacity) {
    doc_.onion = enabled;
    doc_.onionOpacity = std::max(0.f, std::min(1.f, opacity));
    dirty_ = true;
}

void Engine::undo() {
    if (undo_.empty()) return;
    redo_.push_back(doc_);
    doc_ = undo_.back();
    undo_.pop_back();
    clampIndices();
    dirty_ = true;
}

void Engine::redo() {
    if (redo_.empty()) return;
    undo_.push_back(doc_);
    doc_ = redo_.back();
    redo_.pop_back();
    clampIndices();
    dirty_ = true;
}

void Engine::clearLayer() {
    pushHistory();
    clampIndices();
    doc_.frames[doc_.currentFrame].layers[doc_.currentLayer].strokes.clear();
    dirty_ = true;
}

bool Engine::save(const std::string& path) {
    std::ofstream out(path);
    if (!out) return false;
    out << std::fixed << std::setprecision(4);
    out << "ANIMO1\n";
    out << "DOC " << doc_.width << ' ' << doc_.height << ' ' << doc_.fps << ' '
        << doc_.currentFrame << ' ' << doc_.currentLayer << ' '
        << (doc_.onion ? 1 : 0) << ' ' << doc_.onionOpacity << ' '
        << doc_.frames.size() << '\n';
    for (const auto& frame : doc_.frames) {
        out << "FRAME\n";
        for (const auto& layer : frame.layers) {
            out << "LAYER " << (layer.visible ? 1 : 0) << ' ' << layer.opacity << ' '
                << layer.name << ' ' << layer.strokes.size() << '\n';
            for (const auto& stroke : layer.strokes) {
                out << "STROKE " << static_cast<int>(stroke.r) << ' '
                    << static_cast<int>(stroke.g) << ' ' << static_cast<int>(stroke.b) << ' '
                    << static_cast<int>(stroke.a) << ' ' << stroke.size << ' '
                    << (stroke.eraser ? 1 : 0) << ' ' << stroke.points.size();
                for (const auto& point : stroke.points) {
                    out << ' ' << point.x << ' ' << point.y << ' ' << point.pressure;
                }
                out << '\n';
            }
        }
    }
    return out.good();
}

bool Engine::load(const std::string& path) {
    std::ifstream in(path);
    if (!in) return false;
    Document loaded;
    std::string line;
    int frameIndex = -1;
    int layerIndex = -1;
    while (std::getline(in, line)) {
        std::istringstream iss(line);
        std::string tag;
        if (!(iss >> tag)) continue;
        if (tag == "DOC") {
            int w = 0, h = 0, curFrame = 0, curLayer = 0, onion = 1, frameCount = 0;
            float fps = 12.f, onionOpacity = 0.35f;
            if (!(iss >> w >> h >> fps >> curFrame >> curLayer >> onion >> onionOpacity >> frameCount)) {
                return false;
            }
            if (w != doc_.width || h != doc_.height || frameCount <= 0) return false;
            loaded.width = w;
            loaded.height = h;
            loaded.fps = fps;
            loaded.currentFrame = curFrame;
            loaded.currentLayer = curLayer;
            loaded.onion = onion != 0;
            loaded.onionOpacity = onionOpacity;
            loaded.frames.resize(frameCount);
        } else if (tag == "FRAME") {
            ++frameIndex;
            layerIndex = -1;
        } else if (tag == "LAYER") {
            if (frameIndex < 0 || frameIndex >= static_cast<int>(loaded.frames.size())) continue;
            int visible = 1;
            float opacity = 1.f;
            std::string name;
            size_t strokeCount = 0;
            if (!(iss >> visible >> opacity >> name >> strokeCount)) continue;
            Layer layer;
            layer.visible = visible != 0;
            layer.opacity = opacity;
            layer.name = name;
            loaded.frames[frameIndex].layers.push_back(std::move(layer));
            layerIndex = static_cast<int>(loaded.frames[frameIndex].layers.size()) - 1;
        } else if (tag == "STROKE") {
            if (frameIndex < 0 || layerIndex < 0 ||
                frameIndex >= static_cast<int>(loaded.frames.size()) ||
                layerIndex >= static_cast<int>(loaded.frames[frameIndex].layers.size())) {
                continue;
            }
            int r = 0, g = 0, b = 0, a = 255, eraser = 0;
            float size = 12.f;
            size_t pointCount = 0;
            if (!(iss >> r >> g >> b >> a >> size >> eraser >> pointCount)) continue;
            Stroke stroke;
            stroke.r = static_cast<uint8_t>(r);
            stroke.g = static_cast<uint8_t>(g);
            stroke.b = static_cast<uint8_t>(b);
            stroke.a = static_cast<uint8_t>(a);
            stroke.size = size;
            stroke.eraser = eraser != 0;
            for (size_t i = 0; i < pointCount; ++i) {
                Point point;
                if (!(iss >> point.x >> point.y >> point.pressure)) break;
                stroke.points.push_back(point);
            }
            loaded.frames[frameIndex].layers[layerIndex].strokes.push_back(std::move(stroke));
        }
    }
    if (loaded.frames.empty()) return false;
    doc_ = std::move(loaded);
    undo_.clear();
    redo_.clear();
    clampIndices();
    dirty_ = true;
    return true;
}

} // namespace animo
