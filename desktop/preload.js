const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('desk', {
  load: () => ipcRenderer.invoke('load'),
  save: (d) => ipcRenderer.invoke('save', d),
  qr: (text) => ipcRenderer.invoke('qr', text),
  info: () => ipcRenderer.invoke('info'),
  print: () => ipcRenderer.invoke('print'),
  backup: () => ipcRenderer.invoke('backup'),
  restore: () => ipcRenderer.invoke('restore')
});
