#ifndef CHESSMAN_UCI_BRIDGE_H
#define CHESSMAN_UCI_BRIDGE_H

#include <atomic>
#include <condition_variable>
#include <deque>
#include <memory>
#include <mutex>
#include <streambuf>
#include <string>
#include <thread>

namespace chessman {

/**
 * Blocking producer/consumer input streambuf feeding lines to Stockfish's UCI loop.
 */
class CommandInputStreamBuf final : public std::streambuf {
   public:
    void pushLine(const std::string& line);
    void close();

   protected:
    int_type underflow() override;

   private:
    std::mutex              mutex_;
    std::condition_variable cv_;
    std::deque<std::string> queue_;
    std::string             currentLine_;
    bool                    closed_ = false;
};

/**
 * Thread-safe output streambuf capturing complete lines emitted by Stockfish.
 */
class LineOutputStreamBuf final : public std::streambuf {
   public:
    bool popLine(std::string& outLine);
    void close();

   protected:
    int_type        overflow(int_type ch) override;
    std::streamsize xsputn(const char* s, std::streamsize count) override;
    int             sync() override;

   private:
    void appendCharsLocked(const char* data, std::size_t len);

    std::mutex              mutex_;
    std::condition_variable cv_;
    std::deque<std::string> lines_;
    std::string             partial_;
    bool                    closed_ = false;
};

/**
 * Manages the in-process Stockfish UCI engine thread and stream redirection.
 */
class StockfishUciBridge final {
   public:
    StockfishUciBridge() = default;
    ~StockfishUciBridge();

    StockfishUciBridge(const StockfishUciBridge&)            = delete;
    StockfishUciBridge& operator=(const StockfishUciBridge&) = delete;

    bool start();
    bool sendCommand(const std::string& command);
    bool readLine(std::string& outLine);
    void shutdown();

   private:
    void runEngineLoop(std::shared_ptr<CommandInputStreamBuf> inBuf,
                       std::shared_ptr<LineOutputStreamBuf>   outBuf);

    std::mutex                             lifecycleMutex_;
    std::shared_ptr<CommandInputStreamBuf> inBuf_;
    std::shared_ptr<LineOutputStreamBuf>   outBuf_;
    std::thread                            worker_;
    std::atomic<bool>                      running_{false};
};

}  // namespace chessman

#endif  // CHESSMAN_UCI_BRIDGE_H
