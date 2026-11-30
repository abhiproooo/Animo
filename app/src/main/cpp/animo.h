#ifndef ANIMO_ENGINE_H
#define ANIMO_ENGINE_H

#include <cstdint>
#include <string>
#include <vector>

namespace animo {

struct Point {
    float x = 0.f;
    float y = 0.f;
    float pressure = 1.f;
};

struct Stroke {
    uint8_t r = 0, g = 0, b = 0, a = 255;
    float size = 12.f;
    bool eraser = false;
    std::vector<Point> points;
};

struct Layer {
    std::string name = "Layer";
    bool visible = true;
    float opacity = 1.f;
    std::vector<Stroke> strokes;
};

struct Frame {
    std::vector<Layer> layers;
};

struct Document {
    int width = 720;
    int height = 1280;
    float fps = 12.f;
    int currentFrame = 0;
    int currentLayer = 0;
    bool onion = true;
    float onionOpacity = 0.35f;
    std::vector<Frame> frames;

    Document() {
        frames.emplace_back();
        frames[0].layers.emplace_back();
        frames[0].layers[0].name = "Layer1";
    }
};

// RGBA byte buffer laid out as A,R,G,B per pixel (Android ARGB_8888 order).
using Buffer = std::vector<uint8_t>;

class Engine {
public:
    Engine(int width, int height);

    int width() const { return doc_.width; }
    int height() const { return doc_.height; }
    uint8_t* pixels() { return pixels_.data(); }

    void render();
    void invalidate() { dirty_ = true; }

    void beginStroke(float x, float y, uint32_t argb, float size, bool eraser);
    void moveStroke(float x, float y);
    void endStroke();
    void cancelStroke();

    void addFrame();
    void duplicateFrame();
    void deleteFrame();
    void setFrame(int index);
    int frameCount() const { return static_cast<int>(doc_.frames.size()); }
    int currentFrame() const { return doc_.currentFrame; }

    void addLayer();
    void deleteLayer();
    void setLayerVisible(int index, bool visible);
    void setLayerOpacity(int index, float opacity);
    void setLayer(int index);
    int layerCount() const;
    int currentLayer() const { return doc_.currentLayer; }
    bool layerVisible(int index) const;
    float layerOpacity(int index) const;

    void setOnion(bool enabled, float opacity);
    bool onionEnabled() const { return doc_.onion; }
    float onionOpacity() const { return doc_.onionOpacity; }

    void setFps(float fps) { doc_.fps = fps; }
    float fps() const { return doc_.fps; }

    void undo();
    void redo();
    bool canUndo() const { return !undo_.empty(); }
    bool canRedo() const { return !redo_.empty(); }

    void clearLayer();

    bool save(const std::string& path);
    bool load(const std::string& path);

private:
    Document doc_;
    Buffer pixels_;
    Buffer frameBuf_;
    Buffer layerBuf_;
    std::vector<Document> undo_;
    std::vector<Document> redo_;
    bool drawing_ = false;
    bool dirty_ = true;

    void pushHistory();
    void clampIndices();
    void renderFrame(const Frame& frame, Buffer& out);
    void renderLayer(const Layer& layer, Buffer& out);
    void rasterize(const Stroke& stroke, Buffer& out);
    void stampDisc(Buffer& out, float cx, float cy, float radius,
                   uint8_t r, uint8_t g, uint8_t b, uint8_t a,
                   bool eraser);
};

} // namespace animo

#endif // ANIMO_ENGINE_H
