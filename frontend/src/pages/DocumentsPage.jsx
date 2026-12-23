import DocumentItem from '../components/DocumentItem.jsx';
import UploadForm from '../components/UploadForm.jsx';
import useDocuments from '../hooks/useDocuments.js';

export default function DocumentsPage() {
  const { documents, error, reload, upload, remove } = useDocuments();

  return (
    <section>
      <h1 className="text-2xl font-semibold">Documents</h1>
      <div className="mt-6">
        <UploadForm onUpload={upload} />
      </div>

      <div className="mt-8">
        {error && (
          <div role="alert" className="mb-4 rounded-md bg-red-50 px-4 py-3 text-red-800">
            <p>{error.message}</p>
            <button type="button" onClick={reload} className="mt-1 underline">
              Load documents again
            </button>
          </div>
        )}
        {!documents && !error && <p className="text-slate-600">Loading documents…</p>}
        {documents?.length === 0 && (
          <p className="text-slate-600">You have no documents yet. Upload one to get started.</p>
        )}
        {documents?.length > 0 && (
          <ul className="divide-y divide-slate-200 rounded-md border border-slate-200 bg-white">
            {documents.map((document) => (
              <DocumentItem key={document.id} document={document} onDelete={remove} />
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}
