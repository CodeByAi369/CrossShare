#ifndef FILE_RECORD_WIDGET_H
#define FILE_RECORD_WIDGET_H

#include <QWidget>
#include <QLabel>
#include <QPainter>
#include <QPaintEvent>
#include "common_signals.h"
#include "common_utils.h"

namespace Ui {
class FileRecordWidget;
}

class FileInfoLabel;

class FileRecordWidget : public QWidget
{
    Q_OBJECT

public:
    explicit FileRecordWidget(QWidget *parent = nullptr);
    ~FileRecordWidget();

    void setFileOptInfo(const FileOperationRecord &record);
    const FileOperationRecord &recordData() const { return m_fileOptRecord; }
    void updateStatusInfo();
    std::string getClientID() const;
    QByteArray getHashID() const;

private:
    void processClickedOpenFileIcon();
    void processClickedRightIcon();
    void updateUI(const FileOperationRecord &record);
    bool showCancelAllTransferDialog() const;
    bool showTerminateSingleFileTransfer(const QString &fileName) const;
    bool cancelTransferFunctionIsEnabled() const;
    static bool isFullPath(const QString &path);

private:
    Ui::FileRecordWidget *ui;
    FileOperationRecord m_fileOptRecord;
    QLabel *m_openFileLabel;
    FileInfoLabel *m_fileInfoLabel;
};

class FileInfoLabel : public QWidget
{
    Q_OBJECT
public:
    FileInfoLabel(QWidget *parent = nullptr);
    ~FileInfoLabel();

    void setText(const QString &text);

protected:
    void paintEvent(QPaintEvent *event) override;
    void enterEvent(QEvent *event) override;
    void leaveEvent(QEvent *event) override;
    void resizeEvent(QResizeEvent *event) override;
    void updateMaxLenValue();
    QString targetString() const;
    int textWidth(const QString &str) const;

private Q_SLOTS:
    void onTimeout(uint64_t currentIndex);

private:
    QStringList m_strList;
    uint64_t m_index { 0 };
    int m_pos { 0 };
    int m_maxLen { 0 };
    QPointer<QTimer> m_timer;
    QRect m_cacheRect{};
};

#endif // FILE_RECORD_WIDGET_H
