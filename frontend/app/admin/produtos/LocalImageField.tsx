'use client';

import { useState } from 'react';
import Image from 'next/image';
import { FolderOpen, Plus, Trash2 } from 'lucide-react';
import { LOCAL_PRODUCT_IMAGE_PREFIX, LOCAL_PRODUCT_IMAGE_PREFIXES, validateLocalProductImagePath } from '@/utils/localProductImage';
import { Button } from '../_components/ui';
import { Field, Input } from '../_components/form';

type LocalImageFieldProps = {
    paths: string[];
    onChange: (paths: string[]) => void;
    /** Há imagens (salvas ou em upload) antes destas; nesse caso nenhuma daqui é a principal. */
    hasOtherImages: boolean;
};

export function LocalImageField({ paths, onChange, hasOtherImages }: LocalImageFieldProps) {
    const [open, setOpen] = useState(paths.length > 0);
    const [value, setValue] = useState('');
    const [missing, setMissing] = useState(false);

    const candidate = value.trim();
    const validationError = candidate ? validateLocalProductImagePath(candidate) : null;
    const duplicate = candidate !== '' && paths.includes(candidate);
    const error = validationError ?? (duplicate ? 'Esta imagem já foi adicionada.' : null);
    const canPreview = candidate !== '' && validationError === null;

    const add = () => {
        const failure = validateLocalProductImagePath(candidate);
        if (failure || duplicate) return;
        onChange([...paths, candidate]);
        setValue('');
        setMissing(false);
    };

    if (!open) {
        return (
            <Button type="button" onClick={() => setOpen(true)} className="self-start">
                <FolderOpen className="h-4 w-4" aria-hidden="true" /> Usar imagem da pasta assets
            </Button>
        );
    }

    return (
        <div className="space-y-3 rounded-adm-control border border-adm-line p-3">
            <h3 className="text-sm font-medium text-adm-ink">Usar imagem da pasta assets</h3>
            <Field
                label="Caminho da imagem"
                hint={<>Arquivo já existente em {LOCAL_PRODUCT_IMAGE_PREFIXES.map((prefix, index) => (
                    <span key={prefix}>{index > 0 && ' ou '}<code>frontend/public{prefix}</code></span>
                ))}</>}
            >
                <div className="flex gap-2">
                    <Input
                        value={value}
                        onChange={event => { setValue(event.target.value); setMissing(false); }}
                        onKeyDown={event => {
                            if (event.key === 'Enter') {
                                event.preventDefault();
                                add();
                            }
                        }}
                        placeholder={`${LOCAL_PRODUCT_IMAGE_PREFIX}camisa.png`}
                        aria-invalid={error ? true : undefined}
                        spellCheck={false}
                        autoComplete="off"
                    />
                    <Button type="button" onClick={add} disabled={!candidate || error !== null}>
                        <Plus className="h-4 w-4" aria-hidden="true" /> Adicionar
                    </Button>
                </div>
            </Field>
            {error && <p role="alert" className="text-xs text-adm-danger">{error}</p>}
            {canPreview && !duplicate && (
                <div className="flex items-center gap-3">
                    <div className="relative h-24 w-24 shrink-0 overflow-hidden rounded-adm-control border border-adm-line bg-adm-sunken">
                        {!missing && (
                            <Image
                                key={candidate}
                                src={candidate}
                                alt="Prévia da imagem informada"
                                fill
                                sizes="96px"
                                unoptimized
                                onError={() => setMissing(true)}
                                className="object-cover"
                            />
                        )}
                    </div>
                    {missing && <p className="text-xs text-adm-ink-subtle">Arquivo não encontrado nessa pasta. Confira o nome.</p>}
                </div>
            )}
            {paths.length > 0 && (
                <ul className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:grid-cols-6">
                    {paths.map((path, index) => (
                        <li key={path} className="relative aspect-square overflow-hidden rounded-adm-control border border-adm-line bg-adm-sunken">
                            <Image src={path} alt={`Imagem local ${index + 1} do produto`} fill sizes="(max-width: 640px) 50vw, 128px" unoptimized className="object-cover" />
                            <span className="absolute bottom-1 left-1 rounded bg-black/75 px-1.5 py-1 text-[10px] text-white">
                                {index === 0 && !hasOtherImages ? 'Principal' : 'Pasta assets'}
                            </span>
                            <button
                                type="button"
                                onClick={() => onChange(paths.filter((_, pathIndex) => pathIndex !== index))}
                                aria-label={`Remover imagem local ${index + 1}`}
                                className="absolute right-1 top-1 grid h-8 w-8 place-items-center rounded bg-black/75 text-white transition-colors hover:bg-adm-accent focus-visible:outline-2 focus-visible:outline-adm-accent-ink"
                            >
                                <Trash2 className="h-4 w-4" aria-hidden="true" />
                            </button>
                        </li>
                    ))}
                </ul>
            )}
        </div>
    );
}
