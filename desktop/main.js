// 광명부부치과 임플란트 관리 (병원용 데스크탑)
// 환자 기록은 이 컴퓨터 안(사용자 폴더)에만 저장합니다. 인터넷으로 보내지 않습니다.
const { app, BrowserWindow, ipcMain, dialog, Menu } = require('electron');
const path = require('path');
const fs = require('fs');
const QRCode = require('qrcode');

const dataDir = () => app.getPath('userData');
const dataFile = () => path.join(dataDir(), 'data.json');
const autoDir = () => path.join(dataDir(), 'auto-backups');

function today() {
  const d = new Date();
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

function readData() {
  try {
    const d = JSON.parse(fs.readFileSync(dataFile(), 'utf8'));
    if (d && Array.isArray(d.patients)) return d;
  } catch (e) { /* 처음 실행 */ }
  return { v: 1, patients: [] };
}

// 하루 한 번, 첫 저장 때 자동 백업 (최근 30개 보관)
function autoBackup() {
  try {
    if (!fs.existsSync(dataFile())) return;
    fs.mkdirSync(autoDir(), { recursive: true });
    const target = path.join(autoDir(), `auto-${today()}.json`);
    if (fs.existsSync(target)) return;
    fs.copyFileSync(dataFile(), target);
    const old = fs.readdirSync(autoDir()).filter((f) => f.startsWith('auto-')).sort();
    while (old.length > 30) fs.unlinkSync(path.join(autoDir(), old.shift()));
  } catch (e) { /* 자동 백업 실패는 저장을 막지 않음 */ }
}

function writeData(d) {
  autoBackup();
  fs.mkdirSync(dataDir(), { recursive: true });
  const tmp = dataFile() + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(d, null, 1), 'utf8');
  fs.renameSync(tmp, dataFile());
  return true;
}

ipcMain.handle('load', () => readData());
ipcMain.handle('save', (_e, d) => writeData(d));
ipcMain.handle('qr', (_e, text) => QRCode.toDataURL(text, { errorCorrectionLevel: 'L', margin: 2, width: 520 }));
// 임플란트 카드 인쇄: 지금 화면의 인쇄용 영역만 윈도우 인쇄 창으로 보냄
ipcMain.handle('print', (e) => new Promise((resolve) => {
  e.sender.print({ silent: false, printBackground: true }, (ok, reason) => resolve({ ok, reason }));
}));
ipcMain.handle('info', () => ({ dataFile: dataFile(), autoDir: autoDir(), version: app.getVersion() }));

ipcMain.handle('backup', async (e) => {
  const win = BrowserWindow.fromWebContents(e.sender);
  const r = await dialog.showSaveDialog(win, {
    title: 'USB에 백업하기',
    defaultPath: `임플란트기록_백업_${today()}.json`,
    filters: [{ name: '백업 파일', extensions: ['json'] }]
  });
  if (r.canceled || !r.filePath) return { ok: false };
  fs.writeFileSync(r.filePath, JSON.stringify(readData(), null, 1), 'utf8');
  return { ok: true, path: r.filePath };
});

ipcMain.handle('restore', async (e) => {
  const win = BrowserWindow.fromWebContents(e.sender);
  const r = await dialog.showOpenDialog(win, {
    title: '백업 파일 고르기',
    properties: ['openFile'],
    filters: [{ name: '백업 파일', extensions: ['json'] }]
  });
  if (r.canceled || !r.filePaths[0]) return { ok: false };
  try {
    const d = JSON.parse(fs.readFileSync(r.filePaths[0], 'utf8'));
    if (!d || !Array.isArray(d.patients)) return { ok: false, error: '이 파일은 임플란트 백업 파일이 아니에요.' };
    return { ok: true, data: d, count: d.patients.length };
  } catch (err) {
    return { ok: false, error: '파일을 읽을 수 없어요.' };
  }
});

function createWindow() {
  const win = new BrowserWindow({
    width: 1360,
    height: 880,
    minWidth: 900,
    minHeight: 700,
    title: '광명부부치과 임플란트 관리',
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  });
  Menu.setApplicationMenu(null);
  win.maximize();
  win.loadFile('index.html');
  // 외부 링크는 앱 안에서 열지 않음
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
}

// 프로그램이 두 개 열리면 기록이 서로 덮어쓸 수 있으므로 하나만 열리게 함
if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on('second-instance', () => {
    const w = BrowserWindow.getAllWindows()[0];
    if (w) { if (w.isMinimized()) w.restore(); w.focus(); }
  });
  app.whenReady().then(createWindow);
}
app.on('window-all-closed', () => app.quit());
