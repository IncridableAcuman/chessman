#include "uci_bridge.h"

#include <cstring>
#include <iostream>
#include <memory>
#include <utility>

#include "attacks.h"
#include "misc.h"
#include "position.h"
#include "tune.h"
#include "uci.h"

namespace chessman {

namespace {
std::once_flag g_stockfishStaticInitOnce;

void ensureStockfishStaticInit() {
    std::call_once(g_stockfishStaticInitOnce, []() {
        Stockfish::Attacks::init();
        Stockfish::Position::init();
    });
}

struct StreamBufRestorer {
    std::streambuf* origCin;
    std::streambuf* origCout;

    ~StreamBufRestorer() {
        std::cout.flush();
        std::cin.rdbuf(origCin);
        std::cout.rdbuf(origCout);
    }
};
}  // namespace

// --- CommandInputStreamBuf ---

void CommandInputStreamBuf::pushLine(const std::string& line) {
    {
        std::lock_guard<std::mutex> lock(mutex_);
        if (closed_) {
            return;
        }
        queue_.push_back(line + "\n");
    }
    cv_.notify_one();
}

void CommandInputStreamBuf::close() {
    {
        std::lock_guard<std::mutex> lock(mutex_);
        closed_ = true;
    }
    cv_.notify_all();
}

CommandInputStreamBuf::int_type CommandInputStreamBuf::underflow() {
    if (gptr() < egptr()) {
        return traits_type::to_int_type(*gptr());
    }

    std::unique_lock<std::mutex> lock(mutex_);
    cv_.wait(lock, [this]() { return !queue_.empty() || closed_; });

    if (queue_.empty()) {
        return traits_type::eof();
    }

    currentLine_ = std::move(queue_.front());
    queue_.pop_front();
    lock.unlock();

    char* begin = &currentLine_[0];
    setg(begin, begin, begin + currentLine_.size());
    return traits_type::to_int_type(*gptr());
}

// --- LineOutputStreamBuf ---

void LineOutputStreamBuf::appendCharsLocked(const char* data, std::size_t len) {
    bool pushed = false;
    for (std::size_t i = 0; i < len; ++i) {
        const char ch = data[i];
        if (ch == '\n') {
            if (!partial_.empty() && partial_.back() == '\r') {
                partial_.pop_back();
            }
            lines_.push_back(std::move(partial_));
            partial_.clear();
            pushed = true;
        } else {
            partial_.push_back(ch);
        }
    }
    if (pushed) {
        cv_.notify_one();
    }
}

LineOutputStreamBuf::int_type LineOutputStreamBuf::overflow(int_type ch) {
    if (traits_type::eq_int_type(ch, traits_type::eof())) {
        return traits_type::not_eof(ch);
    }
    const char c = traits_type::to_char_type(ch);
    std::lock_guard<std::mutex> lock(mutex_);
    if (!closed_) {
        appendCharsLocked(&c, 1);
    }
    return ch;
}

std::streamsize LineOutputStreamBuf::xsputn(const char* s, std::streamsize count) {
    if (s == nullptr || count <= 0) {
        return 0;
    }
    std::lock_guard<std::mutex> lock(mutex_);
    if (!closed_) {
        appendCharsLocked(s, static_cast<std::size_t>(count));
    }
    return count;
}

int LineOutputStreamBuf::sync() {
    return 0;
}

bool LineOutputStreamBuf::popLine(std::string& outLine) {
    std::unique_lock<std::mutex> lock(mutex_);
    cv_.wait(lock, [this]() { return !lines_.empty() || closed_; });

    if (lines_.empty()) {
        return false;
    }

    outLine = std::move(lines_.front());
    lines_.pop_front();
    return true;
}

void LineOutputStreamBuf::close() {
    {
        std::lock_guard<std::mutex> lock(mutex_);
        if (!partial_.empty()) {
            if (partial_.back() == '\r') {
                partial_.pop_back();
            }
            lines_.push_back(std::move(partial_));
            partial_.clear();
        }
        closed_ = true;
    }
    cv_.notify_all();
}

// --- StockfishUciBridge ---

StockfishUciBridge::~StockfishUciBridge() {
    shutdown();
}

bool StockfishUciBridge::start() {
    std::lock_guard<std::mutex> lock(lifecycleMutex_);
    if (running_.load()) {
        return true;
    }
    if (worker_.joinable()) {
        worker_.join();
    }

    ensureStockfishStaticInit();

    auto inBuf  = std::make_shared<CommandInputStreamBuf>();
    auto outBuf = std::make_shared<LineOutputStreamBuf>();
    inBuf_      = inBuf;
    outBuf_     = outBuf;
    running_.store(true);

    worker_ = std::thread(&StockfishUciBridge::runEngineLoop, this, inBuf, outBuf);
    return true;
}

void StockfishUciBridge::runEngineLoop(std::shared_ptr<CommandInputStreamBuf> inBuf,
                                       std::shared_ptr<LineOutputStreamBuf>   outBuf) {
    StreamBufRestorer restorer{std::cin.rdbuf(), std::cout.rdbuf()};
    std::cin.rdbuf(inBuf.get());
    std::cout.rdbuf(outBuf.get());
    std::cin.clear();
    std::cout.clear();

    const char* argv0 = "stockfish";
    char*       argv[] = {const_cast<char*>(argv0)};
    Stockfish::CommandLine cli(1, argv);
    auto uci = std::make_unique<Stockfish::UCIEngine>(std::move(cli));
    Stockfish::Tune::init(uci->engine_options());

    uci->loop();

    uci.reset();
    outBuf->close();
    running_.store(false);
}

bool StockfishUciBridge::sendCommand(const std::string& command) {
    std::shared_ptr<CommandInputStreamBuf> inBuf;
    {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        if (!running_.load()) {
            return false;
        }
        inBuf = inBuf_;
    }
    if (!inBuf) {
        return false;
    }
    inBuf->pushLine(command);
    return true;
}

bool StockfishUciBridge::readLine(std::string& outLine) {
    std::shared_ptr<LineOutputStreamBuf> outBuf;
    {
        std::lock_guard<std::mutex> lock(lifecycleMutex_);
        outBuf = outBuf_;
    }
    if (!outBuf) {
        return false;
    }
    return outBuf->popLine(outLine);
}

void StockfishUciBridge::shutdown() {
    std::lock_guard<std::mutex> lock(lifecycleMutex_);
    if (inBuf_) {
        inBuf_->pushLine("stop");
        inBuf_->pushLine("quit");
        inBuf_->close();
    }
    if (worker_.joinable()) {
        worker_.join();
    }
    if (outBuf_) {
        outBuf_->close();
    }
    inBuf_.reset();
    outBuf_.reset();
    running_.store(false);
}

}  // namespace chessman
