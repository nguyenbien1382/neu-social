import api from './axios';
import { unwrap } from './unwrap';

export const fileApi = {
  // onProgress(percent) is called with 0-100 while the file is being sent
  upload: (file, onProgress) => {
    const form = new FormData();
    form.append('file', file);
    return api
      .post('/files', form, {
        onUploadProgress: (e) => {
          const total = e.total ?? file.size;
          if (total) onProgress?.(Math.min(100, Math.round((e.loaded / total) * 100)));
        },
      })
      .then(unwrap);
  },
  /** A PDF as an object URL for an <iframe>. The caller revokes it when the preview closes. */
  previewUrl: async (id) => {
    const res = await api.get(`/files/${id}/download`, { params: { inline: true }, responseType: 'blob' });
    return URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }));
  },
  download: async (id, filename) => {
    const res = await api.get(`/files/${id}/download`, { responseType: 'blob' });
    const href = URL.createObjectURL(res.data);
    const a = document.createElement('a');
    a.href = href;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(href), 1000);
  },
};
