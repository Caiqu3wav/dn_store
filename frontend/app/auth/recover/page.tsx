'use client';

import Link from 'next/link';
import { useState } from 'react';
import { ArrowLeft, Check, KeyRound, Loader2, Mail } from 'lucide-react';
import { authService } from '@/services/authService';


export default function RecoverPasswordPage() {
    const [email, setEmail] = useState('');
    const [isLoading, setIsLoading] = useState(false);
    const [isSent, setIsSent] = useState(false);
    const [error, setError] = useState('');

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setIsLoading(true);
        try {
            await authService.forgotPassword({ email });
            setIsSent(true);
        } catch {
            setError('Não foi possível solicitar a redefinição agora. Tente novamente.');
        } finally {
            setIsLoading(false);
        }
    };

    return (
        <div className="flex min-h-[calc(100vh-4.5rem)] items-center justify-center bg-white px-4 py-10 text-[#111111]">
            <div className="w-full max-w-md rounded-2xl border border-gray-200 bg-white p-8 shadow-lg shadow-black/5">
                <div className="mb-6 flex flex-col items-center text-center">
                    <div className="mb-5 flex h-14 w-14 items-center justify-center rounded-full bg-brand-red-primary/10">
                        <KeyRound className="h-7 w-7 text-brand-red-primary" aria-hidden="true" />
                    </div>

                    <h1 className="text-2xl font-bold text-[#111111]">Esqueci minha senha</h1>

                    <p aria-live="polite" className="mt-2 text-sm leading-relaxed text-gray-600">
                        {isSent
                            ? 'Se houver uma conta associada a este e-mail, você receberá um link para redefinir sua senha.'
                            : 'Informe seu e-mail e enviaremos um link seguro para redefinir sua senha.'}
                    </p>
                </div>

                <form onSubmit={handleSubmit}>
                    <label htmlFor="recover-email" className="mb-2 block text-sm font-semibold text-[#111111]">
                        Email
                    </label>

                    <div className="relative">
                        <Mail
                            className="pointer-events-none absolute left-3.5 top-1/2 h-5 w-5 -translate-y-1/2 text-gray-500"
                            aria-hidden="true"
                        />
                        <input
                            id="recover-email"
                            type="email"
                            placeholder="user@example.com"
                            value={email}
                            onChange={(event) => setEmail(event.target.value)}
                            required
                            disabled={isLoading || isSent}
                            className="h-12 w-full rounded-xl border border-gray-300 bg-white pl-11 pr-4 text-base text-[#111111] outline-none transition placeholder:text-gray-500 focus:border-brand-red-primary focus:ring-2 focus:ring-brand-red-primary disabled:cursor-not-allowed disabled:bg-gray-50 disabled:text-gray-600"
                        />
                    </div>

                    {error && (
                        <p
                            role="alert"
                            className="mt-4 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
                        >
                            {error}
                        </p>
                    )}

                    <button
                        type="submit"
                        disabled={isLoading || isSent}
                        className={`mt-6 flex h-12 w-full items-center justify-center gap-2 rounded-xl text-base font-semibold text-white transition focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-red-primary disabled:cursor-not-allowed ${
                            isSent
                                ? 'bg-[#166534]'
                                : 'bg-brand-red-primary enabled:hover:bg-brand-secondary disabled:opacity-70'
                        }`}
                    >
                        {isLoading && <Loader2 className="h-5 w-5 animate-spin" aria-hidden="true" />}
                        {isSent && <Check className="h-5 w-5" aria-hidden="true" />}
                        {isLoading ? 'Enviando...' : isSent ? 'Solicitação enviada' : 'Enviar link'}
                    </button>
                </form>

                <Link
                    href="/auth"
                    className="mt-6 flex items-center justify-center gap-2 rounded-lg px-4 py-3 text-sm font-medium text-gray-600 transition hover:text-brand-red-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-red-primary"
                >
                    <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                    Voltar para o login
                </Link>
            </div>
        </div>
    );
}
